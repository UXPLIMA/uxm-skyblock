package com.uxplima.uxmskyblock.core.domain.access;

public class TemporaryAccessGrantNotFoundException extends RuntimeException {

    public TemporaryAccessGrantNotFoundException(GrantId grantId) {
        super("Temporary access grant not found: " + grantId);
    }
}
