package com.uxplima.uxmskyblock.bukkit.arrival;

import java.util.Objects;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import org.jspecify.annotations.Nullable;

public record Arrival(Player player, @Nullable Location from, Location to, ArrivalCause cause, boolean before) {

    public Arrival {
        Objects.requireNonNull(player, "player must not be null");
        Objects.requireNonNull(to, "to must not be null");
        Objects.requireNonNull(cause, "cause must not be null");
    }
}
