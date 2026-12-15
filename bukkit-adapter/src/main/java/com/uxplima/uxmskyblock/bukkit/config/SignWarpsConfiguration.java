package com.uxplima.uxmskyblock.bukkit.config;

import java.util.Objects;

import org.spongepowered.configurate.ConfigurationNode;

public record SignWarpsConfiguration(boolean enabled, String header) {

    public SignWarpsConfiguration {
        Objects.requireNonNull(header, "header must not be null");
        header = header.strip();
    }

    public static SignWarpsConfiguration defaultConfiguration() {
        return new SignWarpsConfiguration(true, "[islandwarp]");
    }

    public static SignWarpsConfiguration load(ConfigurationNode root) {
        Objects.requireNonNull(root, "root must not be null");
        SignWarpsConfiguration shipped = defaultConfiguration();
        ConfigurationNode sign = root.node("warps", "sign");
        String header = sign.node("header").getString(shipped.header());
        return new SignWarpsConfiguration(
                sign.node("enabled").getBoolean(shipped.enabled()), header.isBlank() ? shipped.header() : header);
    }

    public boolean marks(String firstLine) {
        return enabled && firstLine.strip().equalsIgnoreCase(header);
    }
}
