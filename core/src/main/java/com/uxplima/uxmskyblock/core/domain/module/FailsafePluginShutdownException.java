package com.uxplima.uxmskyblock.core.domain.module;

public final class FailsafePluginShutdownException extends RuntimeException {
    public FailsafePluginShutdownException(String message) {
        super(message);
    }

    public FailsafePluginShutdownException(String message, Throwable cause) {
        super(message, cause);
    }
}
