package com.uxplima.uxmskyblock.core.application.inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.application.trade.TradeJournalPort;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryFingerprint;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationJournalOutcome;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationJournalState;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationOperationId;
import com.uxplima.uxmskyblock.core.domain.inventory.ParticipantApplyState;
import com.uxplima.uxmskyblock.core.domain.inventory.ProfileInventoryRecord;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public final class TradeJournalRecovery {

    public enum Settlement {
        ABORTED,
        ROLLED_FORWARD,
        PUT_BACK,
        RELEASED,
        QUARANTINED,
        REFUSED
    }

    public record Settled(InventoryMutationOperationId operationId, Settlement settlement) {
        public Settled {
            Objects.requireNonNull(operationId, "operationId");
            Objects.requireNonNull(settlement, "settlement");
        }
    }

    private enum Found {
        BEFORE,
        AFTER,
        UNKNOWN
    }

    private final TradeJournalPort journal;
    private final ProfileInventoryCheckpointPort inventories;

    public TradeJournalRecovery(TradeJournalPort journal, ProfileInventoryCheckpointPort inventories) {
        this.journal = Objects.requireNonNull(journal, "journal");
        this.inventories = Objects.requireNonNull(inventories, "inventories");
    }

    public List<Settled> recover(TradeJournalPort.Holder holder, ServerNodeId node) {
        Objects.requireNonNull(holder, "holder");
        Objects.requireNonNull(node, "node");
        List<InventoryMutationOperationId> open = journal.findOpenTrades(holder.profile());
        List<Settled> settled = new ArrayList<>(open.size());
        for (InventoryMutationOperationId trade : open) {
            settled.add(new Settled(trade, settle(trade, holder, node)));
        }
        return List.copyOf(settled);
    }

    private Settlement settle(InventoryMutationOperationId trade, TradeJournalPort.Holder holder, ServerNodeId node) {
        List<TradeJournalPort.Participant> participants = journal.participants(trade);
        Optional<TradeJournalPort.Participant> mine = participants.stream()
                .filter(side -> side.profile().equals(holder.profile()))
                .findFirst();
        if (mine.isEmpty()) {
            return Settlement.REFUSED;
        }
        List<Found> found = new ArrayList<>(participants.size());
        long myVersion = 0;
        for (TradeJournalPort.Participant side : participants) {
            Optional<ProfileInventoryRecord> durable = inventories.loadInventory(side.profile());
            if (side == mine.get()) {
                myVersion = durable.map(ProfileInventoryRecord::version).orElse(0L);
            }
            found.add(classify(side, durable));
        }
        if (found.contains(Found.UNKNOWN)) {
            return outcome(
                    journal.settleTrade(trade, node, holder, InventoryMutationJournalState.RECOVERY_REQUIRED),
                    Settlement.QUARANTINED);
        }
        if (!found.contains(Found.BEFORE)) {
            return outcome(
                    journal.settleTrade(trade, node, holder, InventoryMutationJournalState.COMMITTED),
                    Settlement.ROLLED_FORWARD);
        }
        int index = participants.indexOf(mine.get());
        boolean iHoldMyHalf = found.get(index) == Found.AFTER;
        boolean anotherHoldsItsHalf = false;
        for (int i = 0; i < found.size(); i++) {
            if (i != index && found.get(i) == Found.AFTER) {
                anotherHoldsItsHalf = true;
            }
        }
        InventoryMutationJournalOutcome done = journal.settleSide(
                trade,
                mine.get().index(),
                node,
                holder,
                iHoldMyHalf ? mine.get().beforeInventory() : null,
                myVersion,
                !anotherHoldsItsHalf);
        if (!anotherHoldsItsHalf) {
            return outcome(done, Settlement.ABORTED);
        }
        return outcome(done, iHoldMyHalf ? Settlement.PUT_BACK : Settlement.RELEASED);
    }

    private static Found classify(TradeJournalPort.Participant side, Optional<ProfileInventoryRecord> durable) {
        if (side.applyState() == ParticipantApplyState.REVERTED) {
            return Found.BEFORE;
        }
        String now = InventoryFingerprint.of(
                durable.map(ProfileInventoryRecord::inventoryNbt).orElse(null));
        if (now.equals(side.beforeFingerprint())) {
            return Found.BEFORE;
        }
        if (now.equals(side.afterFingerprint())) {
            return Found.AFTER;
        }
        return Found.UNKNOWN;
    }

    private static Settlement outcome(InventoryMutationJournalOutcome done, Settlement settlement) {
        return done.isSuccess() ? settlement : Settlement.REFUSED;
    }
}
