package com.uxplima.uxmskyblock.core.domain.island;

public sealed interface IslandAuthorityOutcome {

    static IslandAuthorityOutcome success(long epoch) {
        return new Success(epoch);
    }

    static IslandAuthorityOutcome rejected() {
        return Rejected.INSTANCE;
    }

    boolean isSuccess();

    default boolean isRejected() {
        return !isSuccess();
    }

    record Success(long epoch) implements IslandAuthorityOutcome {

        public Success {
            if (epoch < 1) {
                throw new IllegalArgumentException("epoch must be positive: " + epoch);
            }
        }

        @Override
        public boolean isSuccess() {
            return true;
        }
    }

    enum Rejected implements IslandAuthorityOutcome {
        INSTANCE;

        @Override
        public boolean isSuccess() {
            return false;
        }
    }
}
