package com.uxplima.uxmskyblock.bukkit.effect;

import java.util.Map;
import java.util.Objects;

import com.uxplima.uxmlib.condition.action.ActionList;

public record InteractionEffects(Map<String, ActionList> byInteraction) {

    public InteractionEffects {
        Objects.requireNonNull(byInteraction, "byInteraction must not be null");
        byInteraction = Map.copyOf(byInteraction);
    }

    public static InteractionEffects none() {
        return new InteractionEffects(Map.of());
    }

    public ActionList of(String interaction) {
        Objects.requireNonNull(interaction, "interaction must not be null");
        return byInteraction.getOrDefault(interaction, ActionList.of(java.util.List.of()));
    }

    public boolean names(String interaction) {
        Objects.requireNonNull(interaction, "interaction must not be null");
        return !of(interaction).actions().isEmpty();
    }
}
