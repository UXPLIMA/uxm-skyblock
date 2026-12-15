package com.uxplima.uxmskyblock.bukkit.config;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.requirement.Requirement;

public record OneBlockGate(Duration pause, List<Requirement> requires) {

    public static final OneBlockGate OPEN = new OneBlockGate(Duration.ZERO, List.of());

    public OneBlockGate {
        Objects.requireNonNull(pause, "pause");
        if (pause.isNegative()) {
            throw new IllegalArgumentException("a wait is not below nothing: " + pause);
        }
        requires = List.copyOf(requires);
    }

    public boolean isOpen() {
        return pause.isZero() && requires.isEmpty();
    }
}
