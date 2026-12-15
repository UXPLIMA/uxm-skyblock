package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.util.Objects;
import java.util.function.Supplier;

import org.bukkit.plugin.java.JavaPlugin;

import com.uxplima.uxmskyblock.bukkit.dimension.IslandDimensionListener;
import com.uxplima.uxmskyblock.bukkit.freeze.BukkitIslandVisitorEvictionAdapter;
import com.uxplima.uxmskyblock.bukkit.integration.economy.SkyblockEconomyBridge;
import com.uxplima.uxmskyblock.bukkit.listener.IslandProtectionListener;
import com.uxplima.uxmskyblock.core.application.access.TemporaryAccessService;
import com.uxplima.uxmskyblock.core.application.alliance.IslandAllianceService;
import com.uxplima.uxmskyblock.core.application.chat.IslandChatTransportPort;
import com.uxplima.uxmskyblock.core.application.freeze.IslandAdminFreezeService;
import com.uxplima.uxmskyblock.core.application.island.IslandAccessService;
import com.uxplima.uxmskyblock.core.application.island.IslandCacheEviction;
import com.uxplima.uxmskyblock.core.application.membership.IslandMembershipService;
import com.uxplima.uxmskyblock.core.application.membership.MemberAllowance;
import com.uxplima.uxmskyblock.core.application.performance.AdaptiveBackpressureController;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.application.storage.ObjectStoragePort;
import com.uxplima.uxmskyblock.core.domain.storage.StorageBucket;
import com.uxplima.uxmskyblock.persistence.bootstrap.PersistenceBootstrap;
import com.uxplima.uxmskyblock.persistence.storage.LocalFilesystemStorageAdapter;

public final class GameplayWiring extends GameplayParts {

    private final SchedulerPort scheduler;
    private final AdaptiveBackpressureController backpressureController;
    private final IslandAccessService accessService;
    private final BukkitIslandVisitorEvictionAdapter visitorEvictionAdapter;
    private final IslandProtectionListener protectionListener;

    private final GameplayCreationWiring creationWiring;
    private final AdminWiring adminWiring;
    private final StorageBucket backupBucket;
    private final IslandCacheEviction cacheEviction;
    private final OneBlockWiring oneBlockWiring;
    private final SentHolograms sent;

    private final ChunkBlockWiring chunkBlockWiring;
    private final AcidIslandWiring acidIslandWiring;
    private final BoxedWiring boxedWiring;
    private final CaveAndGridWiring caveAndGrid;

    private final PoseidonWiring poseidonWiring;
    private final StrangerRealmsWiring strangerRealmsWiring;
    private final ParkourWiring parkourWiring;
    private final BrixWiring brixWiring;
    private final TradeWiring tradeWiring;
    private final TradeWindsWiring tradeWindsWiring;
    private final PlayerRulesWiring playerRules;
    private final IslandEdgeWiring edgeWiring;
    private final IslandMembershipService membershipService;
    private final EconomicWiring economicWiring;
    private final SocialWiring socialWiring;
    private final com.uxplima.uxmskyblock.bukkit.listener.IslandVisitRecorder visitRecorder;
    private final GameplayProtectionWiring protectionWiring;
    private final GameplayEnvironmentWiring environmentWiring;

    public GameplayWiring(
            JavaPlugin plugin,
            ConfigurationWiring config,
            PersistenceBootstrap persistence,
            AuthorityWiring authority,
            IslandProtectionListener protectionListener,
            IslandAccessService accessService,
            IslandAllianceService allianceService,
            TemporaryAccessService temporaryAccessService,
            BukkitIslandVisitorEvictionAdapter visitorEvictionAdapter,
            IslandAdminFreezeService freezeService,
            SchedulerPort scheduler,
            AdaptiveBackpressureController backpressureController,
            Supplier<SkyblockEconomyBridge> economyBridgeSupplier,
            IslandChatTransportPort chatTransport) {
        this(
                plugin,
                config,
                persistence,
                authority,
                protectionListener,
                accessService,
                allianceService,
                temporaryAccessService,
                visitorEvictionAdapter,
                freezeService,
                scheduler,
                backpressureController,
                economyBridgeSupplier,
                chatTransport,
                new LocalFilesystemStorageAdapter(
                        plugin.getDataFolder().toPath().resolve(PersistenceWiring.ISLAND_BACKUPS)),
                new StorageBucket(PersistenceWiring.DEFAULT_BACKUP_BUCKET));
    }

    public GameplayWiring(
            JavaPlugin plugin,
            ConfigurationWiring config,
            PersistenceBootstrap persistence,
            AuthorityWiring authority,
            IslandProtectionListener protectionListener,
            IslandAccessService accessService,
            IslandAllianceService allianceService,
            TemporaryAccessService temporaryAccessService,
            BukkitIslandVisitorEvictionAdapter visitorEvictionAdapter,
            IslandAdminFreezeService freezeService,
            SchedulerPort scheduler,
            AdaptiveBackpressureController backpressureController,
            Supplier<SkyblockEconomyBridge> economyBridgeSupplier,
            IslandChatTransportPort chatTransport,
            ObjectStoragePort objectStorage,
            StorageBucket backupBucket) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.backpressureController =
                Objects.requireNonNull(backpressureController, "backpressureController must not be null");
        this.accessService = Objects.requireNonNull(accessService, "accessService must not be null");
        this.visitorEvictionAdapter =
                Objects.requireNonNull(visitorEvictionAdapter, "visitorEvictionAdapter must not be null");
        this.protectionListener = Objects.requireNonNull(protectionListener, "protectionListener must not be null");

        String worldName = config.nodeConfig().worldName();

        this.economicWiring = new EconomicWiring(
                plugin, config, persistence, authority, protectionListener, scheduler, economyBridgeSupplier);

        this.sent = SentHolograms.of(plugin);
        this.oneBlockWiring = new OneBlockWiring(
                config,
                persistence,
                scheduler,
                protectionListener,
                authority.sessionCoordinator()::activeProfile,
                new com.uxplima.uxmskyblock.bukkit.oneblock.SentLines(sent.regions(), sent.packets()));
        this.chunkBlockWiring = new ChunkBlockWiring(
                config,
                persistence,
                scheduler,
                protectionListener,
                authority.sessionCoordinator()::activeProfile,
                new com.uxplima.uxmskyblock.bukkit.chunkblock.ChunkSignHolograms(
                        sent.regions(), sent.packets(), sent.clicks()));
        this.acidIslandWiring = new AcidIslandWiring(config, persistence, scheduler, protectionListener);
        this.boxedWiring = new BoxedWiring(
                config, persistence, scheduler, protectionListener, authority.sessionCoordinator()::activeProfile);
        this.poseidonWiring = new PoseidonWiring(config, persistence, scheduler, protectionListener, plugin);
        this.strangerRealmsWiring = new StrangerRealmsWiring(config, persistence, scheduler, protectionListener);
        java.util.function.Predicate<org.bukkit.entity.Player> inPlay =
                player -> authority.sessionCoordinator().inPlay(player.getUniqueId());
        this.parkourWiring = new ParkourWiring(
                config,
                persistence,
                scheduler,
                protectionListener,
                inPlay,
                new com.uxplima.uxmskyblock.bukkit.parkour.ServerGhostStage(
                        plugin, config.parkourConfig().ghost()));
        this.brixWiring = new BrixWiring(config, persistence, scheduler, protectionListener, inPlay);
        this.tradeWiring = new TradeWiring(config, persistence, authority, scheduler);
        this.tradeWindsWiring = new TradeWindsWiring(
                config, persistence, authority, scheduler, protectionListener, economicWiring.bankService());
        this.caveAndGrid = new CaveAndGridWiring(config, scheduler);
        this.creationWiring = new GameplayCreationWiring(
                config,
                persistence,
                authority,
                scheduler,
                backpressureController,
                accessService,
                this.economicWiring.rewardInboxService(),
                this.economicWiring.upgradeService(),
                islandSchematics(plugin, config, scheduler),
                modeStartActions());
        if (this.tradeWindsWiring.enabled()) {
            creationWiring
                    .leaderboardMetrics()
                    .register(new com.uxplima.uxmskyblock.core.application.tradewinds.TradeVolumeMetric(
                            persistence.marketOrdersPort()));
        }
        if (this.parkourWiring.enabled()) {
            creationWiring
                    .leaderboardMetrics()
                    .register(new com.uxplima.uxmskyblock.core.application.parkour.ParkourRunsMetric(
                            this.parkourWiring.service()));
        }
        GameplayLinks.modeBoards(
                creationWiring.leaderboardMetrics(),
                persistence.modeStandingsPort(),
                oneBlockWiring,
                parkourWiring,
                boxedWiring,
                chunkBlockWiring);

        this.playerRules = new PlayerRulesWiring(
                config,
                persistence,
                authority,
                scheduler,
                protectionListener,
                this.economicWiring,
                this.creationWiring);

        this.socialWiring = new SocialWiring(
                config,
                persistence,
                authority,
                allianceService,
                temporaryAccessService,
                this.economicWiring.upgradeService(),
                chatTransport,
                scheduler);
        this.visitRecorder = new com.uxplima.uxmskyblock.bukkit.listener.IslandVisitRecorder(
                protectionListener::findIslandAt,
                authority.sessionCoordinator()::activeProfile,
                this.socialWiring.socialService(),
                scheduler,
                java.time.Clock.systemUTC());

        this.backupBucket = java.util.Objects.requireNonNull(backupBucket, "backupBucket must not be null");
        this.cacheEviction = new IslandCacheEviction();
        this.cacheEviction.whenForgotten(this.economicWiring.upgradeService()::invalidateCache);

        this.adminWiring = new AdminWiring(
                plugin,
                config,
                persistence,
                authority,
                protectionListener,
                visitorEvictionAdapter,
                freezeService,
                scheduler,
                this.backpressureController,
                this.cacheEviction,
                objectStorage);

        this.membershipService = new IslandMembershipService(
                persistence.islandStoragePort(),
                persistence.islandMutationLock(),
                new MemberAllowance(this.economicWiring.upgradeService()));
        this.membershipService.shareProfileLock(
                creationWiring.createIslandUseCase().profileLock());

        this.environmentWiring = new GameplayEnvironmentWiring(
                config,
                persistence,
                authority,
                protectionListener,
                creationWiring.locationService(),
                creationWiring.schematicEngine(),
                scheduler,
                worldName,
                this.economicWiring.upgradeService());
        IslandDimensionListener dimensions = this.environmentWiring.dimensionListener();
        if (dimensions != null) {
            com.uxplima.uxmskyblock.core.application.preset.StarterPresetCatalog presets =
                    this.creationWiring.presetCatalog();
            com.uxplima.uxmskyblock.core.application.gamemode.GameModeHierarchyService hierarchy =
                    this.creationWiring.gameModeHierarchyService();
            dimensions.usePresets(islandId -> persistence
                    .islandStoragePort()
                    .findIslandById(islandId)
                    .flatMap(island -> hierarchy.findInstanceByProfile(island.ownerProfileId()))
                    .flatMap(instance -> presets.findById(instance.rulesetConfig()))
                    .orElse(presets.defaultPreset()));
        }

        this.edgeWiring = new IslandEdgeWiring(
                config,
                persistence,
                scheduler,
                protectionListener,
                this.environmentWiring,
                this.economicWiring,
                this.boxedWiring,
                this.strangerRealmsWiring,
                this.chunkBlockWiring,
                this.membershipService,
                this.cacheEviction);

        this.protectionWiring = new GameplayProtectionWiring(
                config, persistence, authority, protectionListener, temporaryAccessService);
        GameplayLinks.link(this, config, persistence, temporaryAccessService, freezeService);
    }

    public SchedulerPort scheduler() {
        return scheduler;
    }

    @Override
    IslandEdgeWiring edges() {
        return edgeWiring;
    }

    @Override
    PlayerRulesWiring playerRules() {
        return playerRules;
    }

    private java.util.List<
                    com.uxplima.uxmskyblock.core.application.gamemode.CreationActionProvider<
                            com.uxplima.uxmskyblock.bukkit.schematic.IslandStart>>
            modeStartActions() {
        java.util.List<
                        com.uxplima.uxmskyblock.core.application.gamemode.CreationActionProvider<
                                com.uxplima.uxmskyblock.bukkit.schematic.IslandStart>>
                actions = new java.util.ArrayList<>();
        actions.addAll(this.oneBlockWiring.startActions());
        actions.addAll(this.chunkBlockWiring.startActions());
        actions.addAll(this.acidIslandWiring.startActions());
        actions.addAll(this.boxedWiring.startActions());
        actions.addAll(this.poseidonWiring.startActions());
        actions.addAll(this.strangerRealmsWiring.startActions());
        actions.addAll(this.parkourWiring.startActions());
        actions.addAll(this.brixWiring.startActions());
        actions.addAll(this.tradeWindsWiring.startActions());
        caveAndGrid.starts().forEach(actions::add);
        return actions;
    }

    public BrixWiring brixWiring() {
        return brixWiring;
    }

    public TradeWindsWiring tradeWindsWiring() {
        return tradeWindsWiring;
    }

    public TradeWiring tradeWiring() {
        return tradeWiring;
    }

    public ParkourWiring parkourWiring() {
        return parkourWiring;
    }

    public StrangerRealmsWiring strangerRealmsWiring() {
        return strangerRealmsWiring;
    }

    public java.util.concurrent.CompletableFuture<Integer> primeCaveTemplates(
            com.uxplima.uxmskyblock.bukkit.schematic.IslandSchematics files, int dataVersion) {
        return caveAndGrid.primeTemplates(files, dataVersion);
    }

    public PoseidonWiring poseidonWiring() {
        return poseidonWiring;
    }

    public BoxedWiring boxedWiring() {
        return boxedWiring;
    }

    public AcidIslandWiring acidIslandWiring() {
        return acidIslandWiring;
    }

    public ChunkBlockWiring chunkBlockWiring() {
        return chunkBlockWiring;
    }

    public OneBlockWiring oneBlockWiring() {
        return oneBlockWiring;
    }

    public AdaptiveBackpressureController backpressureController() {
        return backpressureController;
    }

    public IslandAccessService accessService() {
        return accessService;
    }

    private static com.uxplima.uxmskyblock.bukkit.schematic.IslandSchematics islandSchematics(
            JavaPlugin plugin, ConfigurationWiring config, SchedulerPort scheduler) {
        com.uxplima.uxmlib.scheduler.Scheduler regions = new com.uxplima.uxmlib.scheduler.PaperScheduler(plugin);
        return new com.uxplima.uxmskyblock.bukkit.schematic.IslandSchematics(
                plugin.getDataFolder().toPath(),
                scheduler::async,
                new com.uxplima.uxmlib.schematic.paper.SchematicPaster(regions)::paste,
                new com.uxplima.uxmlib.schematic.paper.SchematicCapture(regions)::capture,
                config.presetConfig().paste().options());
    }

    public com.uxplima.uxmskyblock.bukkit.schematic.@org.jspecify.annotations.Nullable IslandSchematics
            islandSchematics() {
        return creationWiring.islandSchematics();
    }

    @Override
    GameplayCreationWiring creationWiring() {
        return creationWiring;
    }

    @Override
    GameplayEnvironmentWiring environmentWiring() {
        return environmentWiring;
    }

    @Override
    GameplayProtectionWiring protectionWiring() {
        return protectionWiring;
    }

    @Override
    public AdminWiring adminWiring() {
        return adminWiring;
    }

    @Override
    public EconomicWiring economicWiring() {
        return economicWiring;
    }

    public com.uxplima.uxmskyblock.bukkit.listener.IslandVisitRecorder visitRecorder() {
        return visitRecorder;
    }

    @Override
    public SocialWiring socialWiring() {
        return socialWiring;
    }

    private com.uxplima.uxmskyblock.bukkit.top.@org.jspecify.annotations.Nullable TopDisplayBeat topDisplays;

    public com.uxplima.uxmskyblock.bukkit.top.@org.jspecify.annotations.Nullable TopDisplayBeat topDisplays() {
        return topDisplays;
    }

    SentHolograms sentHolograms() {
        return sent;
    }

    void startTopDisplays(ConfigurationWiring config) {
        if (!config.moduleSettings().isModuleEnabled("leaderboards") || topDisplays != null) {
            return;
        }
        this.topDisplays = GameplayLinks.topDisplays(config, leaderboardService(), locationService(), scheduler, sent);
        this.topDisplays.start();
    }

    public void stopTopDisplays() {
        var running = topDisplays;
        if (running != null) {
            running.close();
        }
    }

    public BukkitIslandVisitorEvictionAdapter visitorEvictionAdapter() {
        return visitorEvictionAdapter;
    }

    public IslandCacheEviction cacheEviction() {
        return cacheEviction;
    }

    public IslandProtectionListener protectionListener() {
        return protectionListener;
    }

    public StorageBucket backupBucket() {
        return backupBucket;
    }

    public IslandMembershipService membershipService() {
        return membershipService;
    }
}
