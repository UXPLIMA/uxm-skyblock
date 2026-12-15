package com.uxplima.uxmskyblock.core.domain.bank;

import java.time.Instant;

import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public sealed interface BankruptcyCycleResult {

    record Paid(long amountDebited, long remainingBalance) implements BankruptcyCycleResult {}

    record GraceEntered(long shortfall, Instant graceUntil, long totalDebt) implements BankruptcyCycleResult {}

    record GraceExtended(long shortfall, Instant graceUntil, long totalDebt) implements BankruptcyCycleResult {}

    record LockoutApplied(long shortfall, long totalDebt) implements BankruptcyCycleResult {}

    record SkippedDisabled() implements BankruptcyCycleResult {}

    record AlreadyCharged(long period) implements BankruptcyCycleResult {}

    record HeldElsewhere(ServerNodeId holder) implements BankruptcyCycleResult {}

    record Deferred(String outcome) implements BankruptcyCycleResult {}
}
