package com.uxplima.uxmskyblock.bukkit.config;

import java.util.Objects;

import org.spongepowered.configurate.ConfigurationNode;

public record SettingsConfiguration(
        boolean stopBorderCrossing, boolean stopRedstoneOffline, boolean stopSpawnersOffline) {

    public static SettingsConfiguration defaultConfiguration() {
        return new SettingsConfiguration(true, true, true);
    }

    public static SettingsConfiguration load(ConfigurationNode rootNode) {
        Objects.requireNonNull(rootNode, "rootNode must not be null");
        SettingsConfiguration defaults = defaultConfiguration();
        ConfigurationNode offline = rootNode.node("offline-islands");
        return new SettingsConfiguration(
                rootNode.node("border", "stop-crossing").getBoolean(defaults.stopBorderCrossing()),
                offline.node("stop-redstone").getBoolean(defaults.stopRedstoneOffline()),
                offline.node("stop-spawners").getBoolean(defaults.stopSpawnersOffline()));
    }

    public boolean anythingOffline() {
        return stopRedstoneOffline || stopSpawnersOffline;
    }
}
