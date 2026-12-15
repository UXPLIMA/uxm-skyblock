package com.uxplima.uxmskyblock.bukkit.config;

import java.time.Duration;
import java.util.Objects;

import com.uxplima.uxmlib.condition.action.ActionList;
import org.jspecify.annotations.Nullable;

public record OneBlockMoment(
        @Nullable String block,
        @Nullable String creature,
        @Nullable String loot,
        ActionList actions,
        @Nullable String text,
        Duration textTime) {

    public static final Duration TEXT_TIME = Duration.ofSeconds(10);

    public OneBlockMoment {
        Objects.requireNonNull(actions, "actions");
        Objects.requireNonNull(textTime, "textTime");
        if (textTime.isNegative() || textTime.isZero()) {
            throw new IllegalArgumentException("a line stays longer than nothing: " + textTime);
        }
    }
}
