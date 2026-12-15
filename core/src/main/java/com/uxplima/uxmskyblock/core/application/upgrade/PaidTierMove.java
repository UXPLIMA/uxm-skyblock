package com.uxplima.uxmskyblock.core.application.upgrade;

import com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome;

public sealed interface PaidTierMove {

    record Moved(BankTransactionOutcome.Success charge) implements PaidTierMove {}

    record Refused(BankTransactionOutcome outcome) implements PaidTierMove {}

    record Raced() implements PaidTierMove {}
}
