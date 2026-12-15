package com.uxplima.uxmskyblock.core.domain.vault;

public final class VaultRecoveryRequiredException extends RuntimeException {

    public VaultRecoveryRequiredException(String message) {
        super(message);
    }

    public VaultRecoveryRequiredException(String message, Throwable cause) {
        super(message, cause);
    }
}
