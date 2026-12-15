package com.uxplima.uxmskyblock.core.domain.storage;

public class StorageChecksumMismatchException extends RuntimeException {

    public StorageChecksumMismatchException(String message) {
        super(message);
    }
}
