package com.uxplima.uxmskyblock.core.domain.lifecycle;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.gamemode.GameModeType;
import com.uxplima.uxmskyblock.core.domain.profile.ProfileType;

public final class LifecyclePolicy {

    private final List<LifecycleRule> rules;

    public LifecyclePolicy(List<LifecycleRule> rules) {
        Objects.requireNonNull(rules, "rules must not be null");
        this.rules = rules.stream()
                .sorted(Comparator.comparingInt(LifecycleRule::specificity))
                .toList();
    }

    public static LifecyclePolicy none() {
        return new LifecyclePolicy(List.of());
    }

    public Set<LifecycleEffect> effects(LifecycleEvent event, GameModeType mode, ProfileType ruleset) {
        Objects.requireNonNull(event, "event must not be null");
        Objects.requireNonNull(mode, "mode must not be null");
        Objects.requireNonNull(ruleset, "ruleset must not be null");
        EnumSet<LifecycleEffect> on = EnumSet.noneOf(LifecycleEffect.class);
        for (LifecycleRule rule : rules) {
            if (!rule.matches(event, mode, ruleset)) {
                continue;
            }
            for (Map.Entry<LifecycleEffect, Boolean> effect : rule.effects().entrySet()) {
                if (effect.getValue()) {
                    on.add(effect.getKey());
                } else {
                    on.remove(effect.getKey());
                }
            }
        }
        return Set.copyOf(on);
    }
}
