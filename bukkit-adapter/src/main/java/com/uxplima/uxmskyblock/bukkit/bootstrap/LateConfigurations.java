package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.util.Objects;

abstract class LateConfigurations {

    volatile com.uxplima.uxmskyblock.bukkit.config.IslandEffectsConfiguration islandEffectsConfig =
            com.uxplima.uxmskyblock.bukkit.config.IslandEffectsConfiguration.defaultConfiguration();

    volatile com.uxplima.uxmskyblock.bukkit.config.BankPayoutsConfiguration bankPayoutsConfig =
            com.uxplima.uxmskyblock.bukkit.config.BankPayoutsConfiguration.defaultConfiguration();

    volatile com.uxplima.uxmskyblock.bukkit.config.StackingConfiguration stackingConfig =
            com.uxplima.uxmskyblock.bukkit.config.StackingConfiguration.defaultConfiguration();

    volatile com.uxplima.uxmskyblock.bukkit.config.SignWarpsConfiguration signWarpsConfig =
            com.uxplima.uxmskyblock.bukkit.config.SignWarpsConfiguration.defaultConfiguration();

    volatile com.uxplima.uxmskyblock.bukkit.config.VisitorsConfiguration visitorsConfig =
            com.uxplima.uxmskyblock.bukkit.config.VisitorsConfiguration.defaultConfiguration();

    volatile com.uxplima.uxmskyblock.bukkit.config.IslandFlyConfiguration flyConfig =
            com.uxplima.uxmskyblock.bukkit.config.IslandFlyConfiguration.defaultConfiguration();

    volatile com.uxplima.uxmskyblock.bukkit.wall.WallConfiguration wallConfig =
            com.uxplima.uxmskyblock.bukkit.wall.WallConfiguration.defaultConfiguration();

    volatile com.uxplima.uxmskyblock.bukkit.config.CarriedStateConfiguration carriedStateConfig =
            com.uxplima.uxmskyblock.bukkit.config.CarriedStateConfiguration.defaultConfiguration();

    volatile com.uxplima.uxmskyblock.bukkit.loot.LootTables lootTables =
            com.uxplima.uxmskyblock.bukkit.loot.LootTables.none();

    public com.uxplima.uxmskyblock.bukkit.config.IslandEffectsConfiguration islandEffectsConfig() {
        return islandEffectsConfig;
    }

    public void useIslandEffectsConfig(com.uxplima.uxmskyblock.bukkit.config.IslandEffectsConfiguration config) {
        this.islandEffectsConfig = Objects.requireNonNull(config, "config must not be null");
    }

    public com.uxplima.uxmskyblock.bukkit.config.BankPayoutsConfiguration bankPayoutsConfig() {
        return bankPayoutsConfig;
    }

    public void useBankPayoutsConfig(com.uxplima.uxmskyblock.bukkit.config.BankPayoutsConfiguration config) {
        this.bankPayoutsConfig = Objects.requireNonNull(config, "config must not be null");
    }

    public com.uxplima.uxmskyblock.bukkit.config.StackingConfiguration stackingConfig() {
        return stackingConfig;
    }

    public void useStackingConfig(com.uxplima.uxmskyblock.bukkit.config.StackingConfiguration config) {
        this.stackingConfig = Objects.requireNonNull(config, "config must not be null");
    }

    public com.uxplima.uxmskyblock.bukkit.config.SignWarpsConfiguration signWarpsConfig() {
        return signWarpsConfig;
    }

    public void useSignWarpsConfig(com.uxplima.uxmskyblock.bukkit.config.SignWarpsConfiguration config) {
        this.signWarpsConfig = Objects.requireNonNull(config, "config must not be null");
    }

    public com.uxplima.uxmskyblock.bukkit.config.VisitorsConfiguration visitorsConfig() {
        return visitorsConfig;
    }

    public void useVisitorsConfig(com.uxplima.uxmskyblock.bukkit.config.VisitorsConfiguration config) {
        this.visitorsConfig = Objects.requireNonNull(config, "config must not be null");
    }

    public com.uxplima.uxmskyblock.bukkit.config.IslandFlyConfiguration flyConfig() {
        return flyConfig;
    }

    public void useFlyConfig(com.uxplima.uxmskyblock.bukkit.config.IslandFlyConfiguration config) {
        this.flyConfig = Objects.requireNonNull(config, "config must not be null");
    }

    public com.uxplima.uxmskyblock.bukkit.wall.WallConfiguration wallConfig() {
        return wallConfig;
    }

    public void useWallConfig(com.uxplima.uxmskyblock.bukkit.wall.WallConfiguration config) {
        this.wallConfig = Objects.requireNonNull(config, "config must not be null");
    }

    public com.uxplima.uxmskyblock.bukkit.config.CarriedStateConfiguration carriedStateConfig() {
        return carriedStateConfig;
    }

    public void useCarriedStateConfig(com.uxplima.uxmskyblock.bukkit.config.CarriedStateConfiguration config) {
        this.carriedStateConfig = Objects.requireNonNull(config, "config must not be null");
    }

    public com.uxplima.uxmskyblock.bukkit.loot.LootTables lootTables() {
        return lootTables;
    }

    public void useLootTables(com.uxplima.uxmskyblock.bukkit.loot.LootTables tables) {
        this.lootTables = Objects.requireNonNull(tables, "tables must not be null");
    }
}
