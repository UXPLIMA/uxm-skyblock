package com.uxplima.uxmskyblock.core.domain.inventory;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.jspecify.annotations.Nullable;

public final class InventoryFingerprint {

    public static final String EMPTY = "0".repeat(64);

    private InventoryFingerprint() {}

    public static String of(byte @Nullable [] serialised) {
        if (serialised == null || serialised.length == 0) {
            return EMPTY;
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(serialised));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java runtime ships SHA-256", e);
        }
    }
}
