package com.uxplima.uxmskyblock.core.application.trade;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.inventory.InventoryFingerprint;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationJournalState;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationOperationId;
import com.uxplima.uxmskyblock.core.domain.result.Result;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public final class TradeExchange {

    private static final Duration EXPIRY = Duration.ofMinutes(2);

    public static final String BUSY = "trade.busy";

    public static final String CHANGED = "trade.changed";

    public static final String NOT_SAVED = "trade.not_saved";

    public static final String IN_DOUBT = "trade.in_doubt";

    public interface LiveSide {

        TradeJournalPort.Holder holder();

        long expectedVersion();

        Result<Snapshot, String> read();

        boolean apply(Snapshot snapshot);

        void putBack(Snapshot snapshot);

        void durableAt(long version);

        void inDoubt();
    }

    @SuppressWarnings("ArrayRecordComponent")
    public record Snapshot(byte[] before, byte[] after) {
        public Snapshot {
            before = Arrays.copyOf(Objects.requireNonNull(before, "before"), before.length);
            after = Arrays.copyOf(Objects.requireNonNull(after, "after"), after.length);
        }

        @Override
        public byte[] before() {
            return Arrays.copyOf(before, before.length);
        }

        @Override
        public byte[] after() {
            return Arrays.copyOf(after, after.length);
        }
    }

    private final TradeJournalPort journal;
    private final ServerNodeId node;

    public TradeExchange(TradeJournalPort journal, ServerNodeId node) {
        this.journal = Objects.requireNonNull(journal, "journal");
        this.node = Objects.requireNonNull(node, "node");
    }

    public Result<InventoryMutationOperationId, String> exchange(List<? extends LiveSide> sides) {
        Objects.requireNonNull(sides, "sides");
        if (sides.size() < 2) {
            throw new IllegalArgumentException("A trade has at least two sides");
        }
        List<Snapshot> snapshots = new ArrayList<>(sides.size());
        List<TradeJournalPort.Side> recorded = new ArrayList<>(sides.size());
        for (LiveSide side : sides) {
            Result<Snapshot, String> read = side.read();
            if (!read.isOk()) {
                return Result.err(read.errorOrThrow());
            }
            Snapshot snapshot = read.orElseThrow();
            snapshots.add(snapshot);
            recorded.add(new TradeJournalPort.Side(
                    side.holder(),
                    side.expectedVersion(),
                    InventoryFingerprint.of(snapshot.before()),
                    InventoryFingerprint.of(snapshot.after()),
                    snapshot.before()));
        }
        InventoryMutationOperationId trade = InventoryMutationOperationId.random();
        try {
            if (!journal.recordIntent(trade, node, recorded, "{}", EXPIRY).isSuccess()) {
                return Result.err(BUSY);
            }
        } catch (RuntimeException unanswered) {
            return Result.err(BUSY);
        }
        List<Integer> changed = new ArrayList<>(sides.size());
        try {
            for (int index = 0; index < sides.size(); index++) {
                if (!sides.get(index).apply(snapshots.get(index))) {
                    return undo(trade, sides, snapshots, changed, CHANGED);
                }
                changed.add(index);
                journal.markApplied(trade, index);
            }
        } catch (RuntimeException failed) {
            return undo(trade, sides, snapshots, changed, CHANGED);
        }
        List<TradeJournalPort.Outcome> outcomes = new ArrayList<>(sides.size());
        for (int index = 0; index < sides.size(); index++) {
            LiveSide side = sides.get(index);
            outcomes.add(new TradeJournalPort.Outcome(
                    side.holder(),
                    side.expectedVersion() + 1,
                    snapshots.get(index).after()));
        }
        boolean committed;
        try {
            committed = journal.commit(trade, node, outcomes).isSuccess();
        } catch (RuntimeException unanswered) {
            committed = false;
        }
        if (committed) {
            return done(trade, sides);
        }
        return undo(trade, sides, snapshots, changed, NOT_SAVED);
    }

    private Result<InventoryMutationOperationId, String> done(
            InventoryMutationOperationId trade, List<? extends LiveSide> sides) {
        for (LiveSide side : sides) {
            side.durableAt(side.expectedVersion() + 2);
        }
        return Result.ok(trade);
    }

    private Result<InventoryMutationOperationId, String> undo(
            InventoryMutationOperationId trade,
            List<? extends LiveSide> sides,
            List<Snapshot> snapshots,
            List<Integer> changed,
            String why) {
        List<TradeJournalPort.Holder> holders = new ArrayList<>(sides.size());
        for (LiveSide side : sides) {
            holders.add(side.holder());
        }
        boolean aborted;
        try {
            aborted = journal.abort(trade, node, holders).isSuccess();
        } catch (RuntimeException unanswered) {
            aborted = false;
        }
        if (aborted) {
            for (int index : changed) {
                sides.get(index).putBack(snapshots.get(index));
            }
            for (LiveSide side : sides) {
                side.durableAt(side.expectedVersion() + 1);
            }
            return Result.err(why);
        }
        if (landed(trade)) {
            return done(trade, sides);
        }
        for (LiveSide side : sides) {
            side.inDoubt();
        }
        return Result.err(IN_DOUBT);
    }

    private boolean landed(InventoryMutationOperationId trade) {
        try {
            return journal.state(trade)
                    .map(InventoryMutationJournalState.COMMITTED::equals)
                    .orElse(false);
        } catch (RuntimeException stillUnanswered) {
            return false;
        }
    }
}
