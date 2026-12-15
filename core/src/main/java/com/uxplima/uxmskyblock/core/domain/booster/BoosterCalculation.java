package com.uxplima.uxmskyblock.core.domain.booster;

import java.util.Locale;
import java.util.Optional;

public enum BoosterCalculation {
    ADDITIVE,

    COMPOUND;

    public static Optional<BoosterCalculation> parse(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String normalized = name.trim().toUpperCase(Locale.ROOT);
        for (BoosterCalculation calc : values()) {
            if (calc.name().equals(normalized)) {
                return Optional.of(calc);
            }
        }
        return Optional.empty();
    }
}
