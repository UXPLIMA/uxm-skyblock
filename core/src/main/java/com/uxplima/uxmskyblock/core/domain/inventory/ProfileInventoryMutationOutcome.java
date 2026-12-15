package com.uxplima.uxmskyblock.core.domain.inventory;

public sealed interface ProfileInventoryMutationOutcome {

    static ProfileInventoryMutationOutcome success(long newVersion) {
        return new Success(newVersion);
    }

    static ProfileInventoryMutationOutcome rejected() {
        return Rejected.INSTANCE;
    }

    boolean isSuccess();

    default boolean isRejected() {
        return !isSuccess();
    }

    record Success(long newVersion) implements ProfileInventoryMutationOutcome {

        public Success {
            if (newVersion < 1) {
                throw new IllegalArgumentException("newVersion must be positive: " + newVersion);
            }
        }

        @Override
        public boolean isSuccess() {
            return true;
        }
    }

    enum Rejected implements ProfileInventoryMutationOutcome {
        INSTANCE;

        @Override
        public boolean isSuccess() {
            return false;
        }
    }
}
