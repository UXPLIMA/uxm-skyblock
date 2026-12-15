package com.uxplima.uxmskyblock.core.domain.upgrade;

import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome;
import org.jspecify.annotations.Nullable;

public sealed interface UpgradePurchaseOutcome {

    record Success(UpgradeId upgradeId, int newTier, long costPaid) implements UpgradePurchaseOutcome {
        public Success {
            Objects.requireNonNull(upgradeId, "upgradeId");
        }
    }

    record MaxTierReached(UpgradeId upgradeId, int currentTier) implements UpgradePurchaseOutcome {
        public MaxTierReached {
            Objects.requireNonNull(upgradeId, "upgradeId");
        }
    }

    record InsufficientFunds(long requiredAmount, long availableAmount) implements UpgradePurchaseOutcome {}

    record PaymentFailed(Kind kind, String reason, @Nullable BankTransactionOutcome bank)
            implements UpgradePurchaseOutcome {
        public PaymentFailed {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(reason, "reason");
        }

        public PaymentFailed(Kind kind, String reason) {
            this(kind, reason, null);
        }

        public enum Kind {
            UNAVAILABLE,
            ELSEWHERE,
            BANK_REFUSED,
            RACED
        }
    }

    record UpgradeNotFound(UpgradeId upgradeId) implements UpgradePurchaseOutcome {
        public UpgradeNotFound {
            Objects.requireNonNull(upgradeId, "upgradeId");
        }
    }
}
