package com.uxplima.uxmskyblock.persistence.session;

public final class SessionPersistenceException extends RuntimeException {

    public SessionPersistenceException(String message) {
        super(message);
    }

    public SessionPersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
