package com.uxplima.uxmskyblock.bukkit.command;

import com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome;

public final class BankRefusalLines {

    private BankRefusalLines() {}

    public static String keyFor(BankTransactionOutcome outcome, String walletKey) {
        return switch (outcome) {
            case BankTransactionOutcome.AuthorityRejected rejected ->
                switch (rejected.kind()) {
                    case NO_ISLAND -> "error.no_island";
                    case NO_AUTHORITY -> "bank.refused_elsewhere";
                    case INVALID_AMOUNT -> "bank.refused_amount";
                    case WALLET_REFUSED -> walletKey;
                    case REFUND_FAILED -> "bank.refund_failed";
                    case NO_ECONOMY -> "bank.no_economy";
                    case BANK_FULL -> "bank.full";
                    case OUTCOME_UNKNOWN -> "bank.outcome_unknown";
                    case OTHER -> "bank.refused";
                };
            case BankTransactionOutcome.StaleVersion _ -> "bank.busy";
            case BankTransactionOutcome.DuplicateOperation _ -> "bank.already_done";
            case BankTransactionOutcome.BankNotFound _ -> "error.no_island";
            case BankTransactionOutcome.InsufficientFunds _ -> "bank.refused";
            case BankTransactionOutcome.Success _ -> "bank.refused";
        };
    }
}
