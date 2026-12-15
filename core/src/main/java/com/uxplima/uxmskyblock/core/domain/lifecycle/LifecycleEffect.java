package com.uxplima.uxmskyblock.core.domain.lifecycle;

import java.util.Locale;
import java.util.Optional;

public enum LifecycleEffect {
    CLEAR_INVENTORY,
    CLEAR_ENDER_CHEST,
    RESET_EXPERIENCE,
    SEND_TO_SPAWN,
    KEEP_INVENTORY,
    KEEP_EXPERIENCE;

    public boolean appliesTo(LifecycleEvent event) {
        return switch (this) {
            case KEEP_INVENTORY, KEEP_EXPERIENCE -> event == LifecycleEvent.DEATH;
            default -> true;
        };
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public static Optional<LifecycleEffect> ofKey(String key) {
        for (LifecycleEffect effect : values()) {
            if (effect.key().equals(key.trim().toLowerCase(Locale.ROOT))) {
                return Optional.of(effect);
            }
        }
        return Optional.empty();
    }
}
