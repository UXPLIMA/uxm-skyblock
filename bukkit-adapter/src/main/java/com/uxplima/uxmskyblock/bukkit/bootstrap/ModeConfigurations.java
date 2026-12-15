package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.util.Objects;

abstract class ModeConfigurations extends LateConfigurations {

    private final com.uxplima.uxmskyblock.bukkit.config.OneBlockConfiguration oneBlockConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.LifecycleConfiguration lifecycleConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.ChunkBlockConfiguration chunkBlockConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.AcidIslandConfiguration acidIslandConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.CaveBlockConfiguration caveBlockConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.SkyGridConfiguration skyGridConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.BoxedConfiguration boxedConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.PoseidonConfiguration poseidonConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.StrangerRealmsConfiguration strangerRealmsConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.ParkourConfiguration parkourConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.BrixConfiguration brixConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.TradeConfiguration tradeConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.TradeWindsConfiguration tradeWindsConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.WebMapConfiguration webMapConfig;

    ModeConfigurations(
            com.uxplima.uxmskyblock.bukkit.config.OneBlockConfiguration oneBlockConfig,
            com.uxplima.uxmskyblock.bukkit.config.LifecycleConfiguration lifecycleConfig,
            com.uxplima.uxmskyblock.bukkit.config.ChunkBlockConfiguration chunkBlockConfig,
            com.uxplima.uxmskyblock.bukkit.config.AcidIslandConfiguration acidIslandConfig,
            com.uxplima.uxmskyblock.bukkit.config.CaveBlockConfiguration caveBlockConfig,
            com.uxplima.uxmskyblock.bukkit.config.SkyGridConfiguration skyGridConfig,
            com.uxplima.uxmskyblock.bukkit.config.BoxedConfiguration boxedConfig,
            com.uxplima.uxmskyblock.bukkit.config.PoseidonConfiguration poseidonConfig,
            com.uxplima.uxmskyblock.bukkit.config.StrangerRealmsConfiguration strangerRealmsConfig,
            com.uxplima.uxmskyblock.bukkit.config.ParkourConfiguration parkourConfig,
            com.uxplima.uxmskyblock.bukkit.config.BrixConfiguration brixConfig,
            com.uxplima.uxmskyblock.bukkit.config.TradeConfiguration tradeConfig,
            com.uxplima.uxmskyblock.bukkit.config.TradeWindsConfiguration tradeWindsConfig,
            com.uxplima.uxmskyblock.bukkit.config.WebMapConfiguration webMapConfig) {
        this.oneBlockConfig = Objects.requireNonNull(oneBlockConfig, "oneBlockConfig must not be null");
        this.lifecycleConfig = Objects.requireNonNull(lifecycleConfig, "lifecycleConfig must not be null");
        this.chunkBlockConfig = Objects.requireNonNull(chunkBlockConfig, "chunkBlockConfig must not be null");
        this.acidIslandConfig = Objects.requireNonNull(acidIslandConfig, "acidIslandConfig must not be null");
        this.caveBlockConfig = Objects.requireNonNull(caveBlockConfig, "caveBlockConfig must not be null");
        this.skyGridConfig = Objects.requireNonNull(skyGridConfig, "skyGridConfig must not be null");
        this.boxedConfig = Objects.requireNonNull(boxedConfig, "boxedConfig must not be null");
        this.poseidonConfig = Objects.requireNonNull(poseidonConfig, "poseidonConfig must not be null");
        this.strangerRealmsConfig =
                Objects.requireNonNull(strangerRealmsConfig, "strangerRealmsConfig must not be null");
        this.parkourConfig = Objects.requireNonNull(parkourConfig, "parkourConfig must not be null");
        this.brixConfig = Objects.requireNonNull(brixConfig, "brixConfig must not be null");
        this.tradeConfig = Objects.requireNonNull(tradeConfig, "tradeConfig must not be null");
        this.tradeWindsConfig = Objects.requireNonNull(tradeWindsConfig, "tradeWindsConfig must not be null");
        this.webMapConfig = Objects.requireNonNull(webMapConfig, "webMapConfig must not be null");
    }

    public com.uxplima.uxmskyblock.bukkit.config.OneBlockConfiguration oneBlockConfig() {
        return oneBlockConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.LifecycleConfiguration lifecycleConfig() {
        return lifecycleConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.ChunkBlockConfiguration chunkBlockConfig() {
        return chunkBlockConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.AcidIslandConfiguration acidIslandConfig() {
        return acidIslandConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.CaveBlockConfiguration caveBlockConfig() {
        return caveBlockConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.SkyGridConfiguration skyGridConfig() {
        return skyGridConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.BoxedConfiguration boxedConfig() {
        return boxedConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.PoseidonConfiguration poseidonConfig() {
        return poseidonConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.StrangerRealmsConfiguration strangerRealmsConfig() {
        return strangerRealmsConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.ParkourConfiguration parkourConfig() {
        return parkourConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.BrixConfiguration brixConfig() {
        return brixConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.TradeConfiguration tradeConfig() {
        return tradeConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.TradeWindsConfiguration tradeWindsConfig() {
        return tradeWindsConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.WebMapConfiguration webMapConfig() {
        return webMapConfig;
    }
}
