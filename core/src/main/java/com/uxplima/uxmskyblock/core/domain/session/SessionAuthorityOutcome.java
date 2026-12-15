package com.uxplima.uxmskyblock.core.domain.session;

public sealed interface SessionAuthorityOutcome {

    static SessionAuthorityOutcome success(long epoch) {
        return new Success(epoch, false);
    }

    static SessionAuthorityOutcome success(long epoch, boolean recovering) {
        return new Success(epoch, recovering);
    }

    static SessionAuthorityOutcome rejected() {
        return Rejected.INSTANCE;
    }

    boolean isSuccess();

    default boolean isRejected() {
        return !isSuccess();
    }

    default boolean isRecovering() {
        return false;
    }

    record Success(long epoch, boolean recovering) implements SessionAuthorityOutcome {

        public Success(long epoch) {
            this(epoch, false);
        }

        public Success {
            if (epoch < 1) {
                throw new IllegalArgumentException("epoch must be positive: " + epoch);
            }
        }

        @Override
        public boolean isSuccess() {
            return true;
        }

        @Override
        public boolean isRecovering() {
            return recovering;
        }
    }

    enum Rejected implements SessionAuthorityOutcome {
        INSTANCE;

        @Override
        public boolean isSuccess() {
            return false;
        }
    }
}
