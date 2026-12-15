package com.uxplima.uxmskyblock.core.domain.bank;

import java.util.Locale;
import java.util.Optional;

public enum BankruptcyStatus {
    SOLVENT("solvent", "Solvent"),

    GRACE("grace", "Grace Period"),

    LOCKED("locked", "Quarantine Lockout");

    private final String key;
    private final String displayName;

    BankruptcyStatus(String key, String displayName) {
        this.key = key;
        this.displayName = displayName;
    }

    public String key() {
        return key;
    }

    public String displayName() {
        return displayName;
    }

    public static Optional<BankruptcyStatus> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (BankruptcyStatus status : values()) {
            if (status.key.equals(normalized)
                    || status.name().toLowerCase(Locale.ROOT).equals(normalized)) {
                return Optional.of(status);
            }
        }
        return Optional.empty();
    }
}
