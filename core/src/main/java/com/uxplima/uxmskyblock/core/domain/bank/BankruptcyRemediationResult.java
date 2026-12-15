package com.uxplima.uxmskyblock.core.domain.bank;

public sealed interface BankruptcyRemediationResult {

    record Settled(long amountPaid, long remainingBalance) implements BankruptcyRemediationResult {}

    record InsufficientFunds(long debtAmount, long currentBalance) implements BankruptcyRemediationResult {}

    record NotInArrears() implements BankruptcyRemediationResult {}

    record PaymentRefused(long debtAmount, String reason) implements BankruptcyRemediationResult {}
}
