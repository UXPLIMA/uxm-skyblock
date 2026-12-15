package com.uxplima.uxmskyblock.persistence.access;

public class TemporaryAccessPersistenceException extends RuntimeException {

    public TemporaryAccessPersistenceException(String message) {
        super(message);
    }

    public TemporaryAccessPersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
