package com.uxplima.uxmskyblock.core.application.bank;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.ToLongFunction;

import com.uxplima.uxmskyblock.core.application.inactivity.PlayerActivityProvider;
import com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome;
import com.uxplima.uxmskyblock.core.domain.bank.IslandBank;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandMember;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public final class IslandBankInterest {

    public static final UUID SYSTEM_INTEREST_ACTOR =
            UUID.nameUUIDFromBytes("island-bank-interest".getBytes(StandardCharsets.UTF_8));

    public record Policy(
            boolean enabled, Duration interval, double percent, Duration activeWithin, long maxPerPaymentMinorUnits) {

        public Policy {
            Objects.requireNonNull(interval, "interval");
            Objects.requireNonNull(activeWithin, "activeWithin");
            if (interval.isZero() || interval.isNegative()) {
                throw new IllegalArgumentException("interval must be positive");
            }
        }

        public long periodOf(Instant now) {
            return Math.floorDiv(now.toEpochMilli(), interval.toMillis());
        }
    }

    public sealed interface Payment {
        record Paid(long amountMinorUnits) implements Payment {}

        record Nothing(String why) implements Payment {}

        record Refused(BankTransactionOutcome outcome) implements Payment {}
    }

    private final IslandBankPort banks;
    private final IslandBankService bank;
    private final PlayerActivityProvider activity;
    private final ToLongFunction<com.uxplima.uxmskyblock.core.domain.identity.IslandId> cap;

    public IslandBankInterest(
            IslandBankPort banks,
            IslandBankService bank,
            PlayerActivityProvider activity,
            ToLongFunction<com.uxplima.uxmskyblock.core.domain.identity.IslandId> cap) {
        this.banks = Objects.requireNonNull(banks, "banks");
        this.bank = Objects.requireNonNull(bank, "bank");
        this.activity = Objects.requireNonNull(activity, "activity");
        this.cap = Objects.requireNonNull(cap, "cap");
    }

    public Payment pay(Island island, Policy policy, Instant now, ServerNodeId node) {
        Objects.requireNonNull(island, "island");
        Objects.requireNonNull(policy, "policy");
        if (!policy.enabled()) {
            return new Payment.Nothing("interest is off");
        }
        if (!playedLately(island, policy.activeWithin(), now)) {
            return new Payment.Nothing("nobody played lately");
        }
        long held = banks.findBankByIslandId(island.id())
                .map(IslandBank::primaryBalanceMinorUnits)
                .orElse(0L);
        long amount = (long) Math.floor(held * policy.percent() / 100.0);
        if (policy.maxPerPaymentMinorUnits() > 0) {
            amount = Math.min(amount, policy.maxPerPaymentMinorUnits());
        }
        long limit = cap.applyAsLong(island.id());
        if (limit != Long.MAX_VALUE) {
            amount = Math.min(amount, Math.max(0L, limit - held));
        }
        if (amount <= 0) {
            return new Payment.Nothing("nothing to pay");
        }
        String key = "interest-" + island.id().value() + "-" + policy.periodOf(now);
        BankTransactionOutcome outcome = bank.depositToIsland(
                island.id(),
                new PlayerUuid(SYSTEM_INTEREST_ACTOR),
                amount,
                "Bank interest",
                node,
                UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)),
                key,
                "BANK_INTEREST");
        return IslandBankService.landed(outcome) ? new Payment.Paid(amount) : new Payment.Refused(outcome);
    }

    private boolean playedLately(Island island, Duration within, Instant now) {
        Instant since = now.minus(within);
        for (IslandMember member : island.members().values()) {
            Instant last = activity.getLastActive(member.playerUuid(), member.profileId())
                    .orElse(Instant.MIN);
            if (!last.isBefore(since)) {
                return true;
            }
        }
        return false;
    }
}
