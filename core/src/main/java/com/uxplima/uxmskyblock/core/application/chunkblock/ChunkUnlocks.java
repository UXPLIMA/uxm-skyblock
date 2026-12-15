package com.uxplima.uxmskyblock.core.application.chunkblock;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.application.bank.BankCurrencies;
import com.uxplima.uxmskyblock.core.application.bank.IslandBankPort;
import com.uxplima.uxmskyblock.core.application.bank.IslandBankService;
import com.uxplima.uxmskyblock.core.application.island.IslandAuthorityPort;
import com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkPayments;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkPos;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkRequirement;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkTerritory;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkTier;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkTiers;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public final class ChunkUnlocks {

    private final ChunkCharges charges = new ChunkCharges(this);

    private static final Logger LOGGER = Logger.getLogger(ChunkUnlocks.class.getName());

    public enum Outcome {
        OPENED,
        PAID,
        ALREADY_PAID,
        NOTHING_TAKEN,
        LEVEL_TOO_LOW,
        NOT_ON_COST,
        NO_BYPASS,
        BANK_REFUSED,
        FAILED,
        ALREADY_OPEN,
        NOT_BESIDE_TERRITORY,
        OUTSIDE_ISLAND,
        NOT_CHUNKBLOCK,
        TAKEN
    }

    public record Offer(
            ChunkPos chunk, ChunkTier tier, ChunkPayments paid, ChunkTerritory.Unlock place, long ladder, long points) {

        public long remaining(ChunkRequirement line) {
            return paid.remaining(line);
        }

        public boolean met(long level) {
            return paid.meets(tier.cost(), level, ladder);
        }
    }

    public record Result(Outcome outcome, long taken, long excess, Optional<ChunkTier> opened, boolean rewards) {

        public Result(Outcome outcome, long taken, long excess, Optional<ChunkTier> opened) {
            this(outcome, taken, excess, opened, opened.isPresent());
        }

        static Result of(Outcome outcome) {
            return new Result(outcome, 0, 0, Optional.empty());
        }
    }

    static final String REWARDED = "rewarded";

    public record IslandPayer(UUID actor, ServerNodeId node) {
        public IslandPayer {
            Objects.requireNonNull(actor, "actor must not be null");
            Objects.requireNonNull(node, "node must not be null");
        }
    }

    final ChunkBlockService service;
    final ChunkPaymentPort payments;
    private final ChunkTiers tiers;
    final IslandBankPort bank;
    private final IslandBankService bankMoves;
    final IslandAuthorityPort authorities;

    public ChunkUnlocks(
            ChunkBlockService service,
            ChunkPaymentPort payments,
            ChunkTiers tiers,
            IslandBankPort bank,
            IslandBankService bankMoves,
            IslandAuthorityPort authorities) {
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.payments = Objects.requireNonNull(payments, "payments must not be null");
        this.tiers = Objects.requireNonNull(tiers, "tiers must not be null");
        this.bank = Objects.requireNonNull(bank, "bank must not be null");
        this.bankMoves = Objects.requireNonNull(bankMoves, "bankMoves must not be null");
        this.authorities = Objects.requireNonNull(authorities, "authorities must not be null");
    }

    public ChunkTiers tiers() {
        return tiers;
    }

    public Optional<Offer> offer(IslandId islandId, ChunkPos chunk, IslandBounds bounds) {
        Objects.requireNonNull(chunk, "chunk must not be null");
        Objects.requireNonNull(bounds, "bounds must not be null");
        return service.territory(islandId)
                .map(territory -> new Offer(
                        chunk,
                        tiers.of(islandId, territory.origin(), chunk),
                        payments.find(islandId, chunk),
                        territory.placeFor(chunk, bounds),
                        territory.nextRequirement(service.rules()),
                        payments.points(islandId)));
    }

    public Result handIn(
            IslandId islandId, ChunkPos chunk, IslandBounds bounds, ChunkRequirement line, long taken, long level) {
        Objects.requireNonNull(line, "line must not be null");
        if (taken < 0) {
            throw new IllegalArgumentException("nothing taken is not below zero: " + taken);
        }
        synchronized (service.lockOf(islandId)) {
            Optional<Offer> read = offer(islandId, chunk, bounds);
            Optional<Result> refused = refusal(read, line);
            if (refused.isPresent()) {
                return new Result(refused.get().outcome(), 0, taken, Optional.empty());
            }
            Offer offer = read.orElseThrow();
            long remaining = offer.remaining(line);
            if (remaining == 0) {
                return new Result(Outcome.ALREADY_PAID, 0, taken, Optional.empty());
            }
            long counted = Math.min(taken, remaining);
            if (counted == 0) {
                return Result.of(Outcome.NOTHING_TAKEN);
            }
            try {
                payments.add(islandId, chunk, line.key(), counted);
            } catch (RuntimeException failed) {
                LOGGER.log(
                        Level.WARNING,
                        failed,
                        () -> "A payment toward a chunk of island " + islandId
                                + " could not be recorded, so it goes back.");
                return new Result(Outcome.FAILED, 0, taken, Optional.empty());
            }
            return settle(islandId, chunk, bounds, offer, line, counted, taken - counted, level);
        }
    }

    public Result payFromIsland(
            IslandId islandId,
            ChunkPos chunk,
            IslandBounds bounds,
            ChunkRequirement line,
            IslandPayer payer,
            long level) {
        Objects.requireNonNull(line, "line must not be null");
        Objects.requireNonNull(payer, "payer must not be null");
        synchronized (service.lockOf(islandId)) {
            Optional<Offer> read = offer(islandId, chunk, bounds);
            Optional<Result> refused = refusal(read, line);
            if (refused.isPresent()) {
                return refused.get();
            }
            Offer offer = read.orElseThrow();
            long remaining = offer.remaining(line);
            if (remaining == 0) {
                return Result.of(Outcome.ALREADY_PAID);
            }
            Optional<Result> paid =
                    switch (line) {
                        case ChunkRequirement.Points points ->
                            Optional.of(charges.spendPoints(islandId, chunk, line, remaining));
                        case ChunkRequirement.Money money
                        when money.from() == ChunkRequirement.Source.ISLAND ->
                            Optional.of(charges.charge(
                                    islandId, chunk, line, BankCurrencies.PRIMARY_COLUMN, remaining, payer));
                        case ChunkRequirement.Currency currency
                        when currency.from() == ChunkRequirement.Source.ISLAND ->
                            Optional.of(charges.charge(
                                    islandId, chunk, line, BankCurrencies.columnOf(currency.id()), remaining, payer));
                        default -> Optional.empty();
                    };
            if (paid.isEmpty()) {
                return Result.of(Outcome.NOT_ON_COST);
            }
            if (paid.get().outcome() != Outcome.PAID) {
                return paid.get();
            }
            return settle(islandId, chunk, bounds, offer, line, paid.get().taken(), 0, level);
        }
    }

    public Result open(IslandId islandId, ChunkPos chunk, IslandBounds bounds, long level) {
        synchronized (service.lockOf(islandId)) {
            Optional<Offer> read = offer(islandId, chunk, bounds);
            if (read.isEmpty()) {
                return Result.of(Outcome.NOT_CHUNKBLOCK);
            }
            Offer offer = read.get();
            if (offer.place() != ChunkTerritory.Unlock.UNLOCKED) {
                return Result.of(Outcome.valueOf(offer.place().name()));
            }
            if (!offer.met(level)) {
                boolean paidUp = offer.tier().cost().stream().allMatch(line -> offer.remaining(line) == 0);
                return Result.of(paidUp ? Outcome.LEVEL_TOO_LOW : Outcome.PAID);
            }
            return charges.openNow(
                    islandId, chunk, bounds, offer.tier(), offer.tier().held(), 0, 0);
        }
    }

    public Result bypass(
            IslandId islandId,
            ChunkPos chunk,
            IslandBounds bounds,
            List<ChunkRequirement> handedIn,
            IslandPayer payer) {
        Objects.requireNonNull(handedIn, "handedIn must not be null");
        Objects.requireNonNull(payer, "payer must not be null");
        synchronized (service.lockOf(islandId)) {
            Optional<Offer> read = offer(islandId, chunk, bounds);
            if (read.isEmpty()) {
                return Result.of(Outcome.NOT_CHUNKBLOCK);
            }
            Offer offer = read.get();
            if (offer.place() != ChunkTerritory.Unlock.UNLOCKED) {
                return Result.of(Outcome.valueOf(offer.place().name()));
            }
            List<ChunkRequirement> bypass = offer.tier().bypass();
            if (bypass.isEmpty()) {
                return Result.of(Outcome.NO_BYPASS);
            }
            List<Runnable> undo = new ArrayList<>();
            for (ChunkRequirement line : bypass) {
                if (handedIn.contains(line)) {
                    continue;
                }
                Result paid =
                        switch (line) {
                            case ChunkRequirement.Points points ->
                                charges.spendPoints(islandId, null, line, line.amount());
                            case ChunkRequirement.Money money
                            when money.from() == ChunkRequirement.Source.ISLAND ->
                                chargeOnly(islandId, line, BankCurrencies.PRIMARY_COLUMN, line.amount(), payer);
                            case ChunkRequirement.Currency currency
                            when currency.from() == ChunkRequirement.Source.ISLAND ->
                                chargeOnly(
                                        islandId, line, BankCurrencies.columnOf(currency.id()), line.amount(), payer);
                            default -> Result.of(Outcome.NOTHING_TAKEN);
                        };
                if (paid.outcome() != Outcome.PAID || paid.taken() < line.amount()) {
                    undo.forEach(Runnable::run);
                    return Result.of(paid.outcome() == Outcome.PAID ? Outcome.NOTHING_TAKEN : paid.outcome());
                }
                undo.add(() -> giveBack(islandId, line, line.amount(), payer));
            }
            Result opened = charges.openNow(islandId, chunk, bounds, offer.tier(), false, 0, 0);
            if (opened.outcome() != Outcome.OPENED) {
                undo.forEach(Runnable::run);
                return Result.of(opened.outcome());
            }
            return opened;
        }
    }

    private static Optional<Result> refusal(Optional<Offer> read, ChunkRequirement line) {
        if (read.isEmpty()) {
            return Optional.of(Result.of(Outcome.NOT_CHUNKBLOCK));
        }
        Offer offer = read.get();
        if (offer.place() != ChunkTerritory.Unlock.UNLOCKED) {
            return Optional.of(Result.of(Outcome.valueOf(offer.place().name())));
        }
        if (!line.paid() || !offer.tier().cost().contains(line)) {
            return Optional.of(Result.of(Outcome.NOT_ON_COST));
        }
        return Optional.empty();
    }

    private Result settle(
            IslandId islandId,
            ChunkPos chunk,
            IslandBounds bounds,
            Offer offer,
            ChunkRequirement line,
            long counted,
            long excess,
            long level) {
        ChunkPayments now = offer.paid().with(line, counted);
        if (!now.meets(offer.tier().cost(), level, offer.ladder())) {
            return new Result(Outcome.PAID, counted, excess, Optional.empty());
        }
        return charges.openNow(
                islandId, chunk, bounds, offer.tier(), offer.tier().held(), counted, excess);
    }

    Result chargeOnly(IslandId islandId, ChunkRequirement line, String column, long amount, IslandPayer payer) {
        BankTransactionOutcome outcome = bankMoves.move(
                islandId, new PlayerUuid(payer.actor()), column, -amount, "Chunk " + line.key(), payer.node());
        if (outcome instanceof BankTransactionOutcome.Success) {
            return new Result(Outcome.PAID, amount, 0, Optional.empty());
        }
        return Result.of(
                outcome instanceof BankTransactionOutcome.InsufficientFunds
                        ? Outcome.NOTHING_TAKEN
                        : Outcome.BANK_REFUSED);
    }

    void giveBack(IslandId islandId, ChunkRequirement line, long amount, IslandPayer payer) {
        try {
            switch (line) {
                case ChunkRequirement.Points points -> payments.addPoints(islandId, amount);
                case ChunkRequirement.Money money -> refund(islandId, BankCurrencies.PRIMARY_COLUMN, amount, payer);
                case ChunkRequirement.Currency currency ->
                    refund(islandId, BankCurrencies.columnOf(currency.id()), amount, payer);
                default -> {}
            }
        } catch (RuntimeException failed) {
            LOGGER.log(
                    Level.SEVERE,
                    failed,
                    () -> "Giving " + amount + " of " + line.key() + " back to island " + islandId
                            + " failed; it is owed to the island.");
        }
    }

    private void refund(IslandId islandId, String column, long amount, IslandPayer payer) {
        BankTransactionOutcome outcome = bankMoves.move(
                islandId, new PlayerUuid(payer.actor()), column, amount, "Chunk payment given back", payer.node());
        if (!(outcome instanceof BankTransactionOutcome.Success)) {
            LOGGER.severe(() -> "Giving " + amount + " of " + column + " back to island " + islandId + " was refused: "
                    + outcome + ". It is owed to the island.");
        }
    }

    static int scaleOf(String column) {
        return BankCurrencies.PRIMARY_COLUMN.equals(column) ? BankCurrencies.PRIMARY_SCALE : 0;
    }
}
