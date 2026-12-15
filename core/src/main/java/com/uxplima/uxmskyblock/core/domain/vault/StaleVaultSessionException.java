package com.uxplima.uxmskyblock.core.domain.vault;

public final class StaleVaultSessionException extends RuntimeException {

    public StaleVaultSessionException(String message) {
        super(message);
    }

    public StaleVaultSessionException(String message, Throwable cause) {
        super(message, cause);
    }
}
