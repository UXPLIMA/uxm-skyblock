package com.uxplima.uxmskyblock.core.domain.bank;

import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

public sealed interface BankTransactionOutcome {

    record Success(IslandBank updatedBank, BankTransaction transaction) implements BankTransactionOutcome {
        public Success {
            Objects.requireNonNull(updatedBank, "updatedBank");
            Objects.requireNonNull(transaction, "transaction");
        }
    }

    record InsufficientFunds(long currentBalance, long requestedDelta) implements BankTransactionOutcome {}

    record StaleVersion(long expectedVersion, long actualVersion) implements BankTransactionOutcome {}

    record AuthorityRejected(Kind kind, String reason) implements BankTransactionOutcome {
        public AuthorityRejected {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(reason, "reason");
        }

        public AuthorityRejected(String reason) {
            this(Kind.OTHER, reason);
        }

        public enum Kind {
            NO_ISLAND,
            NO_AUTHORITY,
            INVALID_AMOUNT,
            WALLET_REFUSED,
            REFUND_FAILED,
            NO_ECONOMY,
            BANK_FULL,
            OUTCOME_UNKNOWN,
            OTHER
        }
    }

    record DuplicateOperation(
            UUID operationId,
            String message,
            @Nullable String status,
            @Nullable String resultCode,
            @Nullable String resultPayload)
            implements BankTransactionOutcome {
        public DuplicateOperation(UUID operationId, String message) {
            this(operationId, message, null, null, null);
        }

        public DuplicateOperation {
            Objects.requireNonNull(operationId, "operationId");
            Objects.requireNonNull(message, "message");
        }
    }

    record BankNotFound(String message) implements BankTransactionOutcome {
        public BankNotFound {
            Objects.requireNonNull(message, "message");
        }
    }
}
