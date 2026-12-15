package com.uxplima.uxmskyblock.bukkit.config;

import java.time.Duration;
import java.util.Objects;

import com.uxplima.uxmlib.common.Durations;
import com.uxplima.uxmskyblock.core.domain.durability.DurabilityMode;
import com.uxplima.uxmskyblock.core.domain.durability.PlayerStateDurabilityConfig;
import org.spongepowered.configurate.ConfigurationNode;

public final class PlayerStateConfigurationAdapter {

    private PlayerStateConfigurationAdapter() {}

    public static PlayerStateDurabilityConfig load(ConfigurationNode rootNode) {
        Objects.requireNonNull(rootNode, "rootNode must not be null");
        ConfigurationNode playerStateNode = rootNode.node("player-state");
        if (playerStateNode.virtual() || playerStateNode.empty()) {
            return PlayerStateDurabilityConfig.defaultPolicy();
        }

        String modeRaw = playerStateNode.node("durability-mode").getString();
        DurabilityMode mode;
        if (modeRaw == null) {
            mode = PlayerStateDurabilityConfig.DEFAULT_DURABILITY_MODE;
        } else if ("HYBRID".equals(modeRaw)) {
            mode = DurabilityMode.HYBRID;
        } else if (modeRaw.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid durability-mode: value must not be blank. Supported modes: [HYBRID]");
        } else {
            throw new IllegalArgumentException("Invalid durability-mode: '" + modeRaw + "'. Supported modes: [HYBRID]");
        }

        String intervalRaw = playerStateNode.node("ambient-checkpoint-interval").getString();
        Duration interval;
        if (intervalRaw == null) {
            interval = PlayerStateDurabilityConfig.DEFAULT_AMBIENT_CHECKPOINT_INTERVAL;
        } else if (intervalRaw.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid duration format for player-state.ambient-checkpoint-interval: value must not be blank");
        } else {
            try {
                interval = Durations.parse(intervalRaw);
            } catch (IllegalArgumentException failure) {
                throw new IllegalArgumentException(
                        "Invalid duration format for player-state.ambient-checkpoint-interval: '" + intervalRaw + "'",
                        failure);
            }
        }

        return PlayerStateDurabilityConfig.of(mode, interval);
    }
}
