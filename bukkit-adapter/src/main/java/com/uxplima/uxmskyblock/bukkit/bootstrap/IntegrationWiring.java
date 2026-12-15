package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.util.List;
import java.util.Objects;

import org.bukkit.plugin.java.JavaPlugin;

import com.uxplima.uxmlib.bedrock.BedrockDetector;
import com.uxplima.uxmlib.bedrock.BedrockScreen;
import com.uxplima.uxmlib.gui.Guis;
import com.uxplima.uxmskyblock.bukkit.api.BukkitSkyblockApiBridge;
import com.uxplima.uxmskyblock.bukkit.bedrock.BedrockFormService;
import com.uxplima.uxmskyblock.bukkit.bedrock.LateBedrockDetector;
import com.uxplima.uxmskyblock.bukkit.bedrock.LateBedrockScreen;
import com.uxplima.uxmskyblock.bukkit.command.IslandCommandTree;
import com.uxplima.uxmskyblock.bukkit.i18n.MessageProvider;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.integration.discord.JavaHttpClientDiscordAdapter;
import com.uxplima.uxmskyblock.bukkit.integration.economy.SkyblockEconomyBridge;
import com.uxplima.uxmskyblock.bukkit.integration.placeholder.PlaceholderCacheEviction;
import com.uxplima.uxmskyblock.bukkit.integration.placeholder.SkyblockPlaceholderExpansion;
import com.uxplima.uxmskyblock.bukkit.menu.IslandControlMenu;
import com.uxplima.uxmskyblock.bukkit.menu.SkyblockMenuEngine;
import com.uxplima.uxmskyblock.bukkit.network.BukkitVelocityBridge;
import com.uxplima.uxmskyblock.bukkit.snapshot.WorldDimensionSnapshotAdapter;
import com.uxplima.uxmskyblock.bukkit.webmap.BlueMapAdapter;
import com.uxplima.uxmskyblock.bukkit.webmap.CompositeWebMapAdapter;
import com.uxplima.uxmskyblock.bukkit.webmap.DynmapAdapter;
import com.uxplima.uxmskyblock.bukkit.webmap.IslandMarkerSynchroniser;
import com.uxplima.uxmskyblock.bukkit.webmap.Pl3xMapAdapter;
import com.uxplima.uxmskyblock.bukkit.webmap.WebMapAdapter;
import com.uxplima.uxmskyblock.core.application.chat.IslandChatTransportPort;
import com.uxplima.uxmskyblock.core.application.discord.IslandDiscordWebhookService;
import com.uxplima.uxmskyblock.core.application.event.DeduplicatingOutboxConsumer;
import com.uxplima.uxmskyblock.core.application.event.DurableEventTransportPort;
import com.uxplima.uxmskyblock.core.application.event.TransactionalOutboxDispatcher;
import com.uxplima.uxmskyblock.core.application.island.IslandAuthorityService;
import com.uxplima.uxmskyblock.core.application.network.ClusterRoutingDirectoryPort;
import com.uxplima.uxmskyblock.core.application.network.IslandNetworkRouter;
import com.uxplima.uxmskyblock.core.application.network.VelocityBridgePort;
import com.uxplima.uxmskyblock.core.application.webmap.IslandWebMapService;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import com.uxplima.uxmskyblock.persistence.bootstrap.PersistenceBootstrap;

public final class IntegrationWiring implements AutoCloseable {

    private final JavaPlugin plugin;
    private final ServerNodeId serverNodeId;
    private final SkyblockEconomyBridge economyBridge;
    private final BedrockDetector bedrockDetector;
    private final BedrockScreen bedrockScreen;
    private final BedrockFormService bedrockFormService;
    private final WorldDimensionSnapshotAdapter worldDimensionSnapshotAdapter;
    private final CompositeWebMapAdapter webMapAdapter;
    private final IslandWebMapService islandWebMapService;
    private final IslandMarkerSynchroniser markerSynchroniser;
    private final IslandControlMenu controlMenu;
    private final SkyblockMenuEngine menuEngine;
    private final SkyblockPlaceholderExpansion placeholderExpansion;
    private final TransactionalOutboxDispatcher outboxDispatcher;
    private final IslandAuthorityService authorityService;
    private final ClusterPlacementWiring clusterPlacement;
    private final Housekeeping housekeeping;

    private @org.jspecify.annotations.Nullable AutoCloseable sagaRecovery;
    private final @org.jspecify.annotations.Nullable AutoCloseable domainEvents;
    private final java.time.Duration authorityHeartbeatInterval;
    private final com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort scheduler;

    private @org.jspecify.annotations.Nullable AutoCloseable authorityHeartbeat;
    private @org.jspecify.annotations.Nullable AutoCloseable boardRefresh;
    private final ClusterTransportWiring clusterTransport;
    private final DurableEventTransportPort eventTransport;
    private final VelocityBridgePort velocityBridge;
    private final ClusterRoutingDirectoryPort clusterRoutingDirectory;
    private final IslandNetworkRouter networkRouter;
    private final IslandDiscordWebhookService discordService;
    private final MessageProvider messageProvider;
    private final Messages messages;
    private final IslandCommandTree commandTree;
    private final BukkitSkyblockApiBridge apiBridge;

    public IntegrationWiring(
            JavaPlugin plugin,
            ConfigurationWiring config,
            PersistenceBootstrap persistence,
            AuthorityWiring authority,
            GameplayWiring gameplay) {
        this(
                plugin,
                config,
                persistence,
                authority,
                gameplay,
                ClusterTransportWiring.create(plugin, config.nodeConfig()));
    }

    public IntegrationWiring(
            JavaPlugin plugin,
            ConfigurationWiring config,
            PersistenceBootstrap persistence,
            AuthorityWiring authority,
            GameplayWiring gameplay,
            ClusterTransportWiring clusterTransport) {
        this.plugin = Objects.requireNonNull(plugin, "plugin must not be null");
        this.clusterTransport = Objects.requireNonNull(clusterTransport, "clusterTransport must not be null");
        this.serverNodeId = config.nodeConfig().nodeId();
        String worldName = config.nodeConfig().worldName();

        this.messages = config.messages();
        this.messageProvider = this.messages.provider();

        this.economyBridge = SkyblockEconomyBridge.createDefault(
                gameplay.bankService(),
                gameplay.scheduler(),
                persistence.economySagaPort(),
                config.bankConfig().currencies());
        var bankCap = new com.uxplima.uxmskyblock.bukkit.bank.BankCap(
                gameplay.upgradeService()::getDefinition, gameplay.upgradeService()::getCurrentTier);
        this.economyBridge.useBalanceCap(bankCap::of);

        this.bedrockDetector = LateBedrockDetector.forServer(plugin.getServer());
        this.bedrockScreen = LateBedrockScreen.forServer(plugin.getServer());
        this.bedrockFormService = new BedrockFormService(bedrockDetector, bedrockScreen, this.messages);
        if (gameplay.resetConfirmationMenu() != null) {
            gameplay.resetConfirmationMenu().setBedrockFormService(this.bedrockFormService);
        }
        if (gameplay.missionsMenu() != null) {
            gameplay.missionsMenu().setBedrockFormService(this.bedrockFormService);
        }
        if (gameplay.boosterMenu() != null) {
            gameplay.boosterMenu().setBedrockFormService(this.bedrockFormService);
        }
        if (gameplay.shopMenu() != null) {
            gameplay.shopMenu().setBedrockFormService(this.bedrockFormService);
        }
        if (gameplay.warpBrowseMenu() != null) {
            gameplay.warpBrowseMenu().setBedrockFormService(this.bedrockFormService);
        }

        this.worldDimensionSnapshotAdapter = new WorldDimensionSnapshotAdapter(plugin, persistence.islandStoragePort());
        this.webMapAdapter = new CompositeWebMapAdapter(List.of(
                new DynmapAdapter(plugin, config.webMapConfig().layer()),
                new BlueMapAdapter(plugin),
                new Pl3xMapAdapter(plugin)));
        this.islandWebMapService = new IslandWebMapService(config.webMapConfig().look());
        this.markerSynchroniser = new IslandMarkerSynchroniser(
                this.webMapAdapter,
                gameplay.locationService(),
                gameplay.scheduler(),
                config.webMapConfig().look().words());

        this.controlMenu = new IslandControlMenu(
                persistence.islandStoragePort(),
                persistence.islandBankPort(),
                persistence.islandUpgradeStoragePort(),
                gameplay.locationService(),
                gameplay.scheduler(),
                worldName,
                authority.sessionCoordinator(),
                this.bedrockFormService,
                this.messages);

        this.menuEngine = new SkyblockMenuEngine(plugin, this.messages, config.dataDir());
        this.menuEngine.loadSpecs();
        this.menuEngine.install();
        this.controlMenu.useMenuEngine(this.menuEngine);
        this.controlMenu.useVaultPages(gameplay.vaultService()::getMaxAllowedPages);
        this.controlMenu.useUpgradeStanding(gameplay.upgradeService()::standing);
        var upgradeWords = new com.uxplima.uxmskyblock.bukkit.menu.UpgradeWords(
                this.messages,
                gameplay.upgradeService()::definitions,
                config.generatorsConfig(),
                config.limitConfig().quotas());
        upgradeWords.useEffectUpgrades(config.islandEffectsConfig().upgrades());
        this.controlMenu.useUpgradeWords(upgradeWords);
        WindowFiles.connect(gameplay, this.menuEngine, this.controlMenu);

        this.placeholderExpansion = new SkyblockPlaceholderExpansion(
                persistence.islandStoragePort(),
                persistence.islandBankPort(),
                persistence.islandUpgradeStoragePort(),
                gameplay.scheduler(),
                authority.sessionCoordinator());
        this.placeholderExpansion.useUpgradeStanding(gameplay.upgradeService()::standing);
        this.placeholderExpansion.useBoards(boards(persistence, gameplay, config));

        this.outboxDispatcher = new TransactionalOutboxDispatcher(
                persistence.outboxPort(), gameplay.scheduler(), serverNodeId.value() + "-outbox");

        this.scheduler = gameplay.scheduler();
        this.housekeeping = new Housekeeping(gameplay, persistence, config.notificationConfig());
        this.authorityService = new IslandAuthorityService(
                persistence.islandAuthorityPort(),
                serverNodeId,
                config.islandWorlds(),
                config.nodeConfig().authorityLease());
        this.authorityHeartbeatInterval = config.nodeConfig().authorityHeartbeatInterval();
        this.eventTransport = this.clusterTransport.eventTransport();
        this.outboxDispatcher.sweepInboxToo(persistence.consumerInboxPort());
        this.outboxDispatcher.registerConsumer(new DeduplicatingOutboxConsumer(
                serverNodeId.value() + "-event-transport",
                persistence.consumerInboxPort(),
                event -> this.eventTransport.publish("uxmskyblock:stream:domain_events", event)));
        this.outboxDispatcher.registerConsumer(new DeduplicatingOutboxConsumer(
                com.uxplima.uxmskyblock.core.application.activity.ActivityFeedProjection.CONSUMER_NAME,
                persistence.consumerInboxPort(),
                new com.uxplima.uxmskyblock.core.application.activity.ActivityFeedProjection(
                        gameplay.activityFeedService(),
                        uuid -> java.util.Optional.ofNullable(
                                plugin.getServer().getOfflinePlayer(uuid).getName()))));

        this.domainEvents = DomainEventSubscription.subscribe(serverNodeId, this.eventTransport, gameplay, persistence);

        this.velocityBridge =
                new BukkitVelocityBridge(plugin, gameplay.scheduler(), authority.sessionCoordinator()::handOff);
        this.clusterRoutingDirectory = this.clusterTransport.clusterRoutingDirectory();
        this.networkRouter = new IslandNetworkRouter(
                serverNodeId,
                persistence.islandAuthorityPort(),
                velocityBridge,
                clusterRoutingDirectory,
                config.nodeConfig().routeCacheTtl());
        this.clusterPlacement = new ClusterPlacementWiring(
                config.nodeConfig(),
                persistence.clusterNodesPort(),
                persistence.islandStoragePort(),
                gameplay.gameModeHierarchyService(),
                this::averageMspt);
        this.networkRouter.usePlacement(clusterPlacement.placement());

        this.discordService = new IslandDiscordWebhookService(
                new JavaHttpClientDiscordAdapter(),
                config.discordConfig().webhookUrls(),
                config.discordConfig().enabled(),
                config.discordConfig().botUsername(),
                config.discordConfig().avatarUrl(),
                config.discordConfig().rateLimitPerSecond(),
                config.discordConfig().embeds());

        gameplay.allianceService().setAnnouncer(this.discordService);
        gameplay.freezeService().setAnnouncer(this.discordService);

        this.commandTree =
                IslandCommandWiring.build(this, plugin, config, persistence, authority, gameplay, housekeeping);

        this.apiBridge = new BukkitSkyblockApiBridge(
                persistence.islandStoragePort(),
                persistence.islandBankPort(),
                persistence.islandLeaderboardPort(),
                gameplay.bankService(),
                gameplay.createIslandUseCase(),
                serverNodeId,
                gameplay.scheduler(),
                authority.sessionCoordinator(),
                worldName);
        this.apiBridge.useLeaderboards(gameplay.leaderboardMetrics());
    }

    public void enable() {
        if (!Guis.isInstalled()) {
            Guis.install(plugin);
        }
        outboxDispatcher.start();
        beat();
        this.authorityHeartbeat =
                scheduler.repeatAsync(this::beat, authorityHeartbeatInterval, authorityHeartbeatInterval);
        economyBridge
                .economyRebinder()
                .ifPresent(rebinder -> plugin.getServer().getPluginManager().registerEvents(rebinder, plugin));
        plugin.getServer()
                .getPluginManager()
                .registerEvents(new PlaceholderCacheEviction(placeholderExpansion), plugin);
        commandTree.register(plugin);
        apiBridge.register();
        housekeeping.start();
    }

    public void whenServerIsUp() {
        placeholderExpansion.registerExpansion("uxplima", plugin.getPluginMeta().getVersion());
        economyBridge.recoverPendingSagas(serverNodeId);
        this.sagaRecovery = economyBridge.keepRecoveringSagas(serverNodeId);
        housekeeping.recoverAfterStart();
    }

    private void closeQuietly(@org.jspecify.annotations.Nullable AutoCloseable task, String what) {
        if (task == null) {
            return;
        }
        try {
            task.close();
        } catch (Exception e) {
            java.util.logging.Logger.getLogger(IntegrationWiring.class.getName())
                    .log(java.util.logging.Level.WARNING, "Stopping " + what + " failed.", e);
        }
    }

    private void closeAuthorityHeartbeat() {
        @org.jspecify.annotations.Nullable AutoCloseable beat = this.authorityHeartbeat;
        this.authorityHeartbeat = null;
        if (beat == null) {
            return;
        }
        try {
            beat.close();
        } catch (Exception e) {
            java.util.logging.Logger.getLogger(IntegrationWiring.class.getName())
                    .log(java.util.logging.Level.WARNING, "Stopping the island authority heartbeat failed.", e);
        }
    }

    private void beat() {
        clusterPlacement.presence().beat(authorityService.heartbeat());
    }

    private double averageMspt() {
        try {
            return plugin.getServer().getAverageTickTime();
        } catch (UnsupportedOperationException perRegion) {
            return 0.0;
        }
    }

    public com.uxplima.uxmskyblock.core.application.network.PlacementStrategies placementStrategies() {
        return clusterPlacement.strategies();
    }

    public IslandAuthorityService authorityService() {
        return authorityService;
    }

    public SkyblockEconomyBridge economyBridge() {
        return economyBridge;
    }

    public BedrockDetector bedrockDetector() {
        return bedrockDetector;
    }

    public BedrockScreen bedrockScreen() {
        return bedrockScreen;
    }

    public BedrockFormService bedrockFormService() {
        return bedrockFormService;
    }

    public WorldDimensionSnapshotAdapter worldDimensionSnapshotAdapter() {
        return worldDimensionSnapshotAdapter;
    }

    public WebMapAdapter webMapAdapter() {
        return webMapAdapter;
    }

    public IslandMarkerSynchroniser markerSynchroniser() {
        return markerSynchroniser;
    }

    public IslandWebMapService islandWebMapService() {
        return islandWebMapService;
    }

    public SkyblockMenuEngine menuEngine() {
        return menuEngine;
    }

    public IslandControlMenu controlMenu() {
        return controlMenu;
    }

    public SkyblockPlaceholderExpansion placeholderExpansion() {
        return placeholderExpansion;
    }

    public TransactionalOutboxDispatcher outboxDispatcher() {
        return outboxDispatcher;
    }

    public DurableEventTransportPort eventTransport() {
        return eventTransport;
    }

    public VelocityBridgePort velocityBridge() {
        return velocityBridge;
    }

    public ClusterRoutingDirectoryPort clusterRoutingDirectory() {
        return clusterRoutingDirectory;
    }

    public IslandNetworkRouter networkRouter() {
        return networkRouter;
    }

    public IslandDiscordWebhookService discordService() {
        return discordService;
    }

    public Messages messages() {
        return messages;
    }

    public MessageProvider messageProvider() {
        return messageProvider;
    }

    public IslandCommandTree commandTree() {
        return commandTree;
    }

    public BukkitSkyblockApiBridge apiBridge() {
        return apiBridge;
    }

    public ClusterTransportWiring clusterTransport() {
        return clusterTransport;
    }

    public IslandChatTransportPort chatTransport() {
        return clusterTransport.chatTransport();
    }

    private com.uxplima.uxmlib.board.BoardAnswers boards(
            PersistenceBootstrap persistence, GameplayWiring gameplay, ConfigurationWiring config) {
        com.uxplima.uxmskyblock.bukkit.top.IslandBoards islandBoards =
                new com.uxplima.uxmskyblock.bukkit.top.IslandBoards(
                        persistence.islandLeaderboardPort(),
                        persistence.islandStoragePort(),
                        uuid -> org.bukkit.Bukkit.getOfflinePlayer(uuid).getName(),
                        () -> config.levelConfig().pointsPerLevel());
        org.spongepowered.configurate.ConfigurationNode node = config.rootNode() == null
                ? org.spongepowered.configurate.BasicConfigurationNode.root()
                : config.rootNode().node("leaderboard");
        int size = Math.max(1, node.node("size").getInt(10));
        java.time.Duration refresh = java.time.Duration.ofSeconds(
                Math.max(5, node.node("refresh-seconds").getInt(60)));
        String emptyHead = node.node("empty-head").getString(com.uxplima.uxmlib.board.BoardSettings.STEVE);
        com.uxplima.uxmlib.board.Leaderboard leaderboard = new com.uxplima.uxmlib.board.Leaderboard(
                com.uxplima.uxmskyblock.bukkit.top.IslandBoards.noHistory(),
                islandBoards.boards(),
                uuid -> {
                    String name = org.bukkit.Bukkit.getOfflinePlayer(uuid).getName();
                    return name == null ? uuid.toString() : name;
                },
                () -> new com.uxplima.uxmlib.board.BoardSettings(
                        size,
                        refresh,
                        java.util.Set.of(com.uxplima.uxmlib.board.BoardPeriod.ALLTIME),
                        new com.uxplima.uxmlib.board.BoardCalendar(
                                java.time.ZoneId.systemDefault(), java.time.DayOfWeek.MONDAY),
                        1,
                        emptyHead),
                java.time.Clock.systemUTC());
        com.uxplima.uxmlib.board.Standings standings = new com.uxplima.uxmlib.board.Standings(
                com.uxplima.uxmskyblock.bukkit.top.IslandBoards.noHistory(), leaderboard);
        this.boardRefresh = gameplay.scheduler().repeatAsync(leaderboard::refresh, java.time.Duration.ZERO, refresh);
        return new com.uxplima.uxmlib.board.BoardAnswers(
                leaderboard,
                standings,
                com.uxplima.uxmskyblock.bukkit.top.IslandBoards.text((key, reader, values) -> {
                    org.bukkit.entity.Player online = reader == null ? null : org.bukkit.Bukkit.getPlayer(reader);
                    net.kyori.adventure.audience.Audience viewer =
                            online != null ? online : org.bukkit.Bukkit.getConsoleSender();
                    net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[] tokens = values.entrySet().stream()
                            .map(entry -> net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed(
                                    entry.getKey(), entry.getValue()))
                            .toArray(net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[]::new);
                    return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                            .serialize(messages.renderPlain(viewer, key, tokens));
                }),
                () -> emptyHead);
    }

    @Override
    public void close() {
        closeQuietly(this.boardRefresh, "the leaderboard refresh");
        this.boardRefresh = null;
        closeAuthorityHeartbeat();
        housekeeping.close();
        closeQuietly(this.sagaRecovery, "the economy saga recovery");
        this.sagaRecovery = null;
        closeQuietly(this.domainEvents, "the island change listener");
        menuEngine.close();
        discordService.close();
        outboxDispatcher.close();
        clusterTransport.close();
        if (Guis.isInstalled()) {
            Guis.uninstall();
        }
        apiBridge.unregister();
    }
}
