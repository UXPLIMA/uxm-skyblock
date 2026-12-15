package com.uxplima.uxmskyblock.core.domain.lifecycle;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.gamemode.GameModeType;
import com.uxplima.uxmskyblock.core.domain.profile.ProfileType;
import org.jspecify.annotations.Nullable;

public record LifecycleRule(
        LifecycleEvent event,
        @Nullable GameModeType mode,
        @Nullable ProfileType ruleset,
        Map<LifecycleEffect, Boolean> effects) {

    public LifecycleRule {
        Objects.requireNonNull(event, "event must not be null");
        Objects.requireNonNull(effects, "effects must not be null");
        for (LifecycleEffect effect : effects.keySet()) {
            if (!effect.appliesTo(event)) {
                throw new IllegalArgumentException(effect.key() + " means nothing on " + event);
            }
        }
        effects = effects.isEmpty() ? Map.of() : Map.copyOf(new EnumMap<>(effects));
    }

    boolean matches(LifecycleEvent at, GameModeType onMode, ProfileType ofRuleset) {
        return event == at && (mode == null || mode == onMode) && (ruleset == null || ruleset == ofRuleset);
    }

    int specificity() {
        return (mode != null ? 1 : 0) + (ruleset != null ? 2 : 0);
    }
}
