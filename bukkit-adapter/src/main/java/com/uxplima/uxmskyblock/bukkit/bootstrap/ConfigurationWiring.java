package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.nio.file.Path;
import java.util.Objects;

import com.uxplima.uxmskyblock.bukkit.config.AllianceConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.AntiAbuseConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.BankConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.BiomeConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.BoosterConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.ChatConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.DimensionConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.DiscordConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.EffectsConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.GeneratorsConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.HomeConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.InactivityConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.InteractablesConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.LevelConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.LimitConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.MissionConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.ModuleSettingsConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.NotificationConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.PerformanceConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.PresetConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.ProtectionConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.RewardInboxConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.SeasonConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.ServerNodeConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.SettingsConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.ShopConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.SocialConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.TemporaryAccessConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.UpgradesConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.VaultConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.WarpConfiguration;
import com.uxplima.uxmskyblock.bukkit.config.WorldConfiguration;
import com.uxplima.uxmskyblock.bukkit.effect.InteractionEffects;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.core.domain.durability.PlayerStateDurabilityConfig;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.CommentedConfigurationNode;

public final class ConfigurationWiring extends ModeConfigurations {

    private final Path dataDir;
    private final @Nullable CommentedConfigurationNode rootNode;
    private final ServerNodeConfiguration nodeConfig;
    private final PlayerStateDurabilityConfig playerStateConfig;
    private final ModuleSettingsConfiguration moduleSettings;
    private final SeasonConfiguration seasonConfig;
    private final SocialConfiguration socialConfig;
    private final DiscordConfiguration discordConfig;
    private final AllianceConfiguration allianceConfig;
    private final ShopConfiguration shopConfig;
    private final TemporaryAccessConfiguration temporaryAccessConfig;
    private final RewardInboxConfiguration rewardConfig;
    private final WarpConfiguration warpConfig;
    private final VaultConfiguration vaultConfig;
    private final ChatConfiguration chatConfig;
    private final InactivityConfiguration inactivityConfig;
    private final MissionConfiguration missionConfig;
    private final LevelConfiguration levelConfig;
    private final BiomeConfiguration biomeConfig;
    private final InteractionEffects effectsConfig;
    private final DimensionConfiguration dimensionConfig;
    private final LimitConfiguration limitConfig;
    private final AntiAbuseConfiguration antiAbuseConfig;
    private final BoosterConfiguration boosterConfig;
    private final BankConfiguration bankConfig;
    private final SettingsConfiguration settingsConfig;
    private final ProtectionConfiguration protectionConfig;
    private final PerformanceConfiguration performanceConfig;
    private final InteractablesConfiguration interactablesConfig;
    private final WorldConfiguration worldConfig;
    private final UpgradesConfiguration upgradesConfig;
    private final GeneratorsConfiguration generatorsConfig;
    private final PresetConfiguration presetConfig;
    final Messages messages;
    private final HomeConfiguration homeConfig;
    private final com.uxplima.uxmskyblock.bukkit.config.RoleConfiguration roleConfig;
    private final NotificationConfiguration notificationConfig;

    ConfigurationWiring(
            Path dataDir,
            @Nullable CommentedConfigurationNode rootNode,
            ServerNodeConfiguration nodeConfig,
            PlayerStateDurabilityConfig playerStateConfig,
            ModuleSettingsConfiguration moduleSettings,
            SeasonConfiguration seasonConfig,
            SocialConfiguration socialConfig,
            DiscordConfiguration discordConfig,
            AllianceConfiguration allianceConfig,
            ShopConfiguration shopConfig,
            TemporaryAccessConfiguration temporaryAccessConfig,
            RewardInboxConfiguration rewardConfig,
            WarpConfiguration warpConfig,
            VaultConfiguration vaultConfig,
            ChatConfiguration chatConfig,
            InactivityConfiguration inactivityConfig,
            MissionConfiguration missionConfig,
            LevelConfiguration levelConfig,
            BiomeConfiguration biomeConfig,
            InteractionEffects effectsConfig,
            DimensionConfiguration dimensionConfig,
            LimitConfiguration limitConfig,
            AntiAbuseConfiguration antiAbuseConfig,
            BoosterConfiguration boosterConfig,
            BankConfiguration bankConfig,
            SettingsConfiguration settingsConfig,
            ProtectionConfiguration protectionConfig,
            PerformanceConfiguration performanceConfig,
            InteractablesConfiguration interactablesConfig,
            WorldConfiguration worldConfig,
            UpgradesConfiguration upgradesConfig,
            GeneratorsConfiguration generatorsConfig,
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
            com.uxplima.uxmskyblock.bukkit.config.WebMapConfiguration webMapConfig,
            PresetConfiguration presetConfig) {
        super(
                oneBlockConfig,
                lifecycleConfig,
                chunkBlockConfig,
                acidIslandConfig,
                caveBlockConfig,
                skyGridConfig,
                boxedConfig,
                poseidonConfig,
                strangerRealmsConfig,
                parkourConfig,
                brixConfig,
                tradeConfig,
                tradeWindsConfig,
                webMapConfig);
        this.dataDir = Objects.requireNonNull(dataDir, "dataDir must not be null");
        this.rootNode = rootNode;
        this.nodeConfig = Objects.requireNonNull(nodeConfig, "nodeConfig must not be null");
        this.playerStateConfig = Objects.requireNonNull(playerStateConfig, "playerStateConfig must not be null");
        this.moduleSettings = Objects.requireNonNull(moduleSettings, "moduleSettings must not be null");
        this.seasonConfig = Objects.requireNonNull(seasonConfig, "seasonConfig must not be null");
        this.socialConfig = Objects.requireNonNull(socialConfig, "socialConfig must not be null");
        this.discordConfig = Objects.requireNonNull(discordConfig, "discordConfig must not be null");
        this.allianceConfig = Objects.requireNonNull(allianceConfig, "allianceConfig must not be null");
        this.shopConfig = Objects.requireNonNull(shopConfig, "shopConfig must not be null");
        this.temporaryAccessConfig =
                Objects.requireNonNull(temporaryAccessConfig, "temporaryAccessConfig must not be null");
        this.rewardConfig = Objects.requireNonNull(rewardConfig, "rewardConfig must not be null");
        this.warpConfig = Objects.requireNonNull(warpConfig, "warpConfig must not be null");
        this.vaultConfig = Objects.requireNonNull(vaultConfig, "vaultConfig must not be null");
        this.chatConfig = Objects.requireNonNull(chatConfig, "chatConfig must not be null");
        this.inactivityConfig = Objects.requireNonNull(inactivityConfig, "inactivityConfig must not be null");
        this.missionConfig = Objects.requireNonNull(missionConfig, "missionConfig must not be null");
        this.levelConfig = Objects.requireNonNull(levelConfig, "levelConfig must not be null");
        this.biomeConfig = Objects.requireNonNull(biomeConfig, "biomeConfig must not be null");
        this.effectsConfig = Objects.requireNonNull(effectsConfig, "effectsConfig must not be null");
        this.dimensionConfig = Objects.requireNonNull(dimensionConfig, "dimensionConfig must not be null");
        this.limitConfig = Objects.requireNonNull(limitConfig, "limitConfig must not be null");
        this.antiAbuseConfig = Objects.requireNonNull(antiAbuseConfig, "antiAbuseConfig must not be null");
        this.boosterConfig = Objects.requireNonNull(boosterConfig, "boosterConfig must not be null");
        this.bankConfig = Objects.requireNonNull(bankConfig, "bankConfig must not be null");
        this.settingsConfig = Objects.requireNonNull(settingsConfig, "settingsConfig must not be null");
        this.protectionConfig = Objects.requireNonNull(protectionConfig, "protectionConfig must not be null");
        this.performanceConfig = Objects.requireNonNull(performanceConfig, "performanceConfig must not be null");
        this.interactablesConfig = Objects.requireNonNull(interactablesConfig, "interactablesConfig must not be null");
        this.worldConfig = Objects.requireNonNull(worldConfig, "worldConfig must not be null");
        this.upgradesConfig = Objects.requireNonNull(upgradesConfig, "upgradesConfig must not be null");
        this.generatorsConfig = Objects.requireNonNull(generatorsConfig, "generatorsConfig must not be null");
        this.presetConfig = Objects.requireNonNull(presetConfig, "presetConfig must not be null");
        this.messages = ConfigurationSupport.buildMessages(rootNode, dataDir);
        this.homeConfig = HomeConfiguration.load(rootNode);
        this.roleConfig = com.uxplima.uxmskyblock.bukkit.config.RoleConfiguration.load(rootNode);
        this.notificationConfig = rootNode != null
                ? NotificationConfiguration.load(rootNode)
                : NotificationConfiguration.defaultConfiguration();
    }

    public static ConfigurationWiring of(
            Path dataDir,
            @Nullable CommentedConfigurationNode rootNode,
            ServerNodeConfiguration nodeConfig,
            PlayerStateDurabilityConfig playerStateConfig,
            ModuleSettingsConfiguration moduleSettings,
            SeasonConfiguration seasonConfig,
            SocialConfiguration socialConfig,
            DiscordConfiguration discordConfig,
            AllianceConfiguration allianceConfig,
            ShopConfiguration shopConfig,
            TemporaryAccessConfiguration temporaryAccessConfig,
            RewardInboxConfiguration rewardConfig,
            WarpConfiguration warpConfig,
            VaultConfiguration vaultConfig,
            ChatConfiguration chatConfig,
            InactivityConfiguration inactivityConfig,
            MissionConfiguration missionConfig,
            LevelConfiguration levelConfig,
            DimensionConfiguration dimensionConfig,
            LimitConfiguration limitConfig,
            AntiAbuseConfiguration antiAbuseConfig,
            BoosterConfiguration boosterConfig,
            BankConfiguration bankConfig,
            SettingsConfiguration settingsConfig,
            ProtectionConfiguration protectionConfig,
            PerformanceConfiguration performanceConfig,
            InteractablesConfiguration interactablesConfig,
            WorldConfiguration worldConfig,
            UpgradesConfiguration upgradesConfig,
            GeneratorsConfiguration generatorsConfig,
            PresetConfiguration presetConfig) {
        ConfigurationWiring wiring = new ConfigurationWiring(
                dataDir,
                rootNode,
                nodeConfig,
                playerStateConfig,
                moduleSettings,
                seasonConfig,
                socialConfig,
                discordConfig,
                allianceConfig,
                shopConfig,
                temporaryAccessConfig,
                rewardConfig,
                warpConfig,
                vaultConfig,
                chatConfig,
                inactivityConfig,
                missionConfig,
                levelConfig,
                BiomeConfiguration.defaultConfiguration(),
                EffectsConfiguration.defaultConfiguration(),
                dimensionConfig,
                limitConfig,
                antiAbuseConfig,
                boosterConfig,
                bankConfig,
                settingsConfig,
                protectionConfig,
                performanceConfig,
                interactablesConfig,
                worldConfig,
                upgradesConfig,
                generatorsConfig,
                com.uxplima.uxmskyblock.bukkit.config.OneBlockConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.LifecycleConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.ChunkBlockConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.AcidIslandConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.CaveBlockConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.SkyGridConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.BoxedConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.PoseidonConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.StrangerRealmsConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.ParkourConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.BrixConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.TradeConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.TradeWindsConfiguration.defaultConfiguration(),
                com.uxplima.uxmskyblock.bukkit.config.WebMapConfiguration.defaultConfiguration(),
                presetConfig);
        wiring.validate();
        return wiring;
    }

    public void validate() {
        ConfigurationSupport.validate(this);
    }

    public Path dataDir() {
        return dataDir;
    }

    public NotificationConfiguration notificationConfig() {
        return notificationConfig;
    }

    public HomeConfiguration homeConfig() {
        return homeConfig;
    }

    public com.uxplima.uxmskyblock.bukkit.config.RoleConfiguration roleConfig() {
        return roleConfig;
    }

    public Messages messages() {
        return messages;
    }

    public @Nullable CommentedConfigurationNode rootNode() {
        return rootNode;
    }

    public ServerNodeConfiguration nodeConfig() {
        return nodeConfig;
    }

    public PlayerStateDurabilityConfig playerStateConfig() {
        return playerStateConfig;
    }

    public ModuleSettingsConfiguration moduleSettings() {
        return moduleSettings;
    }

    public SeasonConfiguration seasonConfig() {
        return seasonConfig;
    }

    public SocialConfiguration socialConfig() {
        return socialConfig;
    }

    public DiscordConfiguration discordConfig() {
        return discordConfig;
    }

    public AllianceConfiguration allianceConfig() {
        return allianceConfig;
    }

    public ShopConfiguration shopConfig() {
        return shopConfig;
    }

    public TemporaryAccessConfiguration temporaryAccessConfig() {
        return temporaryAccessConfig;
    }

    public RewardInboxConfiguration rewardConfig() {
        return rewardConfig;
    }

    public WarpConfiguration warpConfig() {
        return warpConfig;
    }

    public VaultConfiguration vaultConfig() {
        return vaultConfig;
    }

    public ChatConfiguration chatConfig() {
        return chatConfig;
    }

    public InactivityConfiguration inactivityConfig() {
        return inactivityConfig;
    }

    public MissionConfiguration missionConfig() {
        return missionConfig;
    }

    public LevelConfiguration levelConfig() {
        return levelConfig;
    }

    public BiomeConfiguration biomeConfig() {
        return biomeConfig;
    }

    public InteractionEffects effectsConfig() {
        return effectsConfig;
    }

    public DimensionConfiguration dimensionConfig() {
        return dimensionConfig;
    }

    public LimitConfiguration limitConfig() {
        return limitConfig;
    }

    public AntiAbuseConfiguration antiAbuseConfig() {
        return antiAbuseConfig;
    }

    public BoosterConfiguration boosterConfig() {
        return boosterConfig;
    }

    public BankConfiguration bankConfig() {
        return bankConfig;
    }

    public SettingsConfiguration settingsConfig() {
        return settingsConfig;
    }

    public ProtectionConfiguration protectionConfig() {
        return protectionConfig;
    }

    public PerformanceConfiguration performanceConfig() {
        return performanceConfig;
    }

    public InteractablesConfiguration interactablesConfig() {
        return interactablesConfig;
    }

    public WorldConfiguration worldConfig() {
        return worldConfig;
    }

    public UpgradesConfiguration upgradesConfig() {
        return upgradesConfig;
    }

    public PresetConfiguration presetConfig() {
        return presetConfig;
    }

    public GeneratorsConfiguration generatorsConfig() {
        return generatorsConfig;
    }

    public java.util.List<String> islandWorlds() {
        return presetConfig.worlds(nodeConfig.worldName());
    }
}
