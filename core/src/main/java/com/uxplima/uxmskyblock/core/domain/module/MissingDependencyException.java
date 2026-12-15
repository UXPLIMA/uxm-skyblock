package com.uxplima.uxmskyblock.core.domain.module;

public final class MissingDependencyException extends RuntimeException {
    public MissingDependencyException(String message) {
        super(message);
    }
}
