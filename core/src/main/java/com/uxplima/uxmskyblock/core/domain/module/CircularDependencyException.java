package com.uxplima.uxmskyblock.core.domain.module;

public final class CircularDependencyException extends RuntimeException {
    public CircularDependencyException(String message) {
        super(message);
    }
}
