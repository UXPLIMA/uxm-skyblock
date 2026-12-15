package com.uxplima.uxmskyblock.bukkit.config;

import java.util.List;
import java.util.Objects;

import com.uxplima.uxmlib.condition.action.ActionList;

public record OneBlockLists(ActionList breaker, ActionList members, double chance) {

    public static final List<String> EVENTS = List.of("began", "finished", "first-finished", "lucky");

    public static final String LUCKY = "lucky";

    public OneBlockLists {
        Objects.requireNonNull(breaker, "breaker");
        Objects.requireNonNull(members, "members");
        if (!(chance >= 0 && chance <= 1)) {
            throw new IllegalArgumentException("a chance is from 0 to 1: " + chance);
        }
    }

    public OneBlockLists(ActionList breaker, ActionList members) {
        this(breaker, members, 1);
    }

    public boolean isEmpty() {
        return breaker.actions().isEmpty() && members.actions().isEmpty();
    }
}
