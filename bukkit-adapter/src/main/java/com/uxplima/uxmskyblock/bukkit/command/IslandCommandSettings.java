package com.uxplima.uxmskyblock.bukkit.command;

import com.uxplima.uxmskyblock.bukkit.bootstrap.SkyblockReloader;
import com.uxplima.uxmskyblock.bukkit.config.TemporaryAccessConfiguration;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator;
import com.uxplima.uxmskyblock.bukkit.vault.IslandVaultWindow;
import com.uxplima.uxmskyblock.bukkit.webmap.IslandMarkerSynchroniser;
import com.uxplima.uxmskyblock.core.application.activity.ActivityFeedService;
import com.uxplima.uxmskyblock.core.application.alliance.IslandAllianceService;
import com.uxplima.uxmskyblock.core.application.backup.BackupService;
import com.uxplima.uxmskyblock.core.application.backup.IslandBackupService;
import com.uxplima.uxmskyblock.core.application.bank.IslandBankruptcyService;
import com.uxplima.uxmskyblock.core.application.home.HomeService;
import com.uxplima.uxmskyblock.core.application.membership.IslandMembershipService;
import com.uxplima.uxmskyblock.core.application.mission.IslandMissionService;
import com.uxplima.uxmskyblock.core.application.name.IslandNameService;
import com.uxplima.uxmskyblock.core.application.network.IslandNetworkRouter;
import com.uxplima.uxmskyblock.core.application.reward.RewardInboxService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.application.season.IslandSeasonService;
import com.uxplima.uxmskyblock.core.application.snapshot.IslandRestoreService;
import com.uxplima.uxmskyblock.core.application.social.IslandSocialService;
import com.uxplima.uxmskyblock.core.application.warp.IslandWarpService;
import com.uxplima.uxmskyblock.core.domain.access.CurrentNodeProcessIdentity;
import com.uxplima.uxmskyblock.core.domain.storage.StorageBucket;
import org.jspecify.annotations.Nullable;

abstract class IslandCommandSettings {

    final ModeVerbs modes;

    IslandCommandSettings(SchedulerPort schedulerPort, PlayerSessionCoordinator sessionCoordinator, Messages messages) {
        this.modes = new ModeVerbs(schedulerPort, sessionCoordinator, messages);
    }

    volatile @Nullable HomeService homeService;

    volatile @Nullable ActivityFeedService activityFeedService;

    volatile @Nullable IslandBankruptcyService bankruptcyService;

    volatile @Nullable IslandNameService nameService;

    volatile @Nullable IslandNetworkRouter networkRouter;

    volatile @Nullable IslandRestoreService restoreService;

    volatile @Nullable BackupService backupService;

    volatile @Nullable StorageBucket backupBucket;

    volatile @Nullable IslandBackupService islandBackupService;

    volatile com.uxplima.uxmskyblock.core.application.backup.@Nullable DatabaseDisasterBackupService
            databaseBackupService;

    volatile @Nullable IslandMembershipService membershipService;

    volatile @Nullable IslandSeasonService seasonService;

    volatile @Nullable SkyblockReloader reloader;

    volatile java.util.function.Supplier<java.util.List<com.uxplima.uxmlib.health.HealthCheck>> healthChecks =
            java.util.List::of;

    volatile @Nullable IslandWarpService warpService;

    volatile com.uxplima.uxmskyblock.bukkit.effect.@Nullable InteractionEffects interactionEffects;

    volatile com.uxplima.uxmskyblock.bukkit.config.@Nullable AntiAbuseConfiguration antiAbuseConfiguration;

    volatile com.uxplima.uxmskyblock.bukkit.config.@Nullable BiomeConfiguration biomeConfiguration;

    volatile java.time.Duration recalculationCooldown =
            com.uxplima.uxmskyblock.core.application.worth.RecalculationGate.DEFAULT_COOLDOWN;

    volatile com.uxplima.uxmskyblock.bukkit.menu.@Nullable IslandWarpBrowseMenu warpBrowseMenu;

    volatile com.uxplima.uxmskyblock.bukkit.menu.@Nullable HomeList homeList;

    volatile com.uxplima.uxmskyblock.bukkit.menu.@Nullable TopList topList;

    volatile com.uxplima.uxmskyblock.bukkit.menu.@Nullable PresetList presetList;

    volatile com.uxplima.uxmskyblock.bukkit.menu.@Nullable SocialWindows socialWindows;

    volatile com.uxplima.uxmskyblock.core.application.membership.@Nullable IslandRoleShaper roleShaper;

    volatile com.uxplima.uxmskyblock.bukkit.config.RoleConfiguration roleConfiguration =
            com.uxplima.uxmskyblock.bukkit.config.RoleConfiguration.defaults();

    volatile com.uxplima.uxmskyblock.bukkit.config.PresetChoices presetChoices =
            com.uxplima.uxmskyblock.bukkit.config.PresetChoices.DEFAULT;

    volatile @Nullable IslandSocialService socialService;

    volatile @Nullable IslandAllianceService allianceService;

    volatile @Nullable RewardInboxService rewardInboxService;

    volatile @Nullable IslandMarkerSynchroniser markerSynchroniser;

    volatile @Nullable IslandMissionService missionService;

    volatile @Nullable TemporaryAccessConfiguration temporaryAccessConfiguration;

    volatile @Nullable CurrentNodeProcessIdentity nodeProcessIdentity;

    volatile com.uxplima.uxmskyblock.core.application.profile.@Nullable ProfileTypes profileTypes;

    volatile com.uxplima.uxmskyblock.core.application.notification.@Nullable NotificationService notificationService;

    volatile com.uxplima.uxmskyblock.bukkit.menu.@Nullable BorderWindow borderWindow;

    volatile com.uxplima.uxmskyblock.bukkit.menu.@Nullable ActivityWindow activityWindow;

    volatile java.util.function.Predicate<com.uxplima.uxmskyblock.core.domain.preset.StarterPreset> playableKinds =
            preset -> true;

    volatile java.util.function.BiConsumer<org.bukkit.entity.Player, String> bankMoved = (player, currency) -> {};

    volatile java.util.function.Supplier<com.uxplima.uxmskyblock.bukkit.schematic.@Nullable IslandSchematics>
            schematics = () -> null;

    volatile @Nullable IslandVaultWindow vaultWindow;

    public void setBankruptcyService(@Nullable IslandBankruptcyService bankruptcyService) {
        this.bankruptcyService = bankruptcyService;
    }

    public @Nullable IslandBankruptcyService bankruptcyService() {
        return bankruptcyService;
    }

    public void setActivityFeedService(@Nullable ActivityFeedService activityFeedService) {
        this.activityFeedService = activityFeedService;
    }

    public void useTemporaryAccess(
            TemporaryAccessConfiguration configuration,
            CurrentNodeProcessIdentity nodeProcessIdentity,
            com.uxplima.uxmskyblock.core.application.profile.ProfileTypes profileTypes) {
        this.temporaryAccessConfiguration = configuration;
        this.nodeProcessIdentity = nodeProcessIdentity;
        this.profileTypes = profileTypes;
    }

    public void useActivityFeed(com.uxplima.uxmskyblock.core.application.activity.ActivityFeedService service) {
        this.activityFeedService = service;
    }

    public void useNotifications(com.uxplima.uxmskyblock.core.application.notification.NotificationService service) {
        this.notificationService = service;
    }

    public void setVaultWindow(@Nullable IslandVaultWindow vaultWindow) {
        this.vaultWindow = vaultWindow;
    }

    public void setHomeService(@Nullable HomeService homeService) {
        this.homeService = homeService;
    }

    public void setNameService(@Nullable IslandNameService nameService) {
        this.nameService = nameService;
    }

    public @Nullable IslandNameService nameService() {
        return nameService;
    }

    public void setNetworkRouter(@Nullable IslandNetworkRouter networkRouter) {
        this.networkRouter = networkRouter;
    }

    public @Nullable IslandNetworkRouter networkRouter() {
        return networkRouter;
    }

    public void setRestoreService(@Nullable IslandRestoreService restoreService) {
        this.restoreService = restoreService;
    }

    public @Nullable IslandRestoreService restoreService() {
        return restoreService;
    }

    public void setWarpService(@Nullable IslandWarpService warpService) {
        this.warpService = warpService;
    }

    public void setInteractionEffects(com.uxplima.uxmskyblock.bukkit.effect.@Nullable InteractionEffects effects) {
        this.interactionEffects = effects;
    }

    public void setAntiAbuseConfiguration(
            com.uxplima.uxmskyblock.bukkit.config.@Nullable AntiAbuseConfiguration configuration) {
        this.antiAbuseConfiguration = configuration;
    }

    public void setBiomeConfiguration(
            com.uxplima.uxmskyblock.bukkit.config.@Nullable BiomeConfiguration configuration) {
        this.biomeConfiguration = configuration;
    }

    public void setRecalculationCooldown(java.time.Duration cooldown) {
        this.recalculationCooldown = java.util.Objects.requireNonNull(cooldown, "cooldown must not be null");
    }

    public void useRoleShaper(
            com.uxplima.uxmskyblock.core.application.membership.@Nullable IslandRoleShaper shaper,
            com.uxplima.uxmskyblock.bukkit.config.RoleConfiguration configuration) {
        this.roleShaper = shaper;
        this.roleConfiguration = java.util.Objects.requireNonNull(configuration, "configuration must not be null");
    }

    public void useBorderWindow(com.uxplima.uxmskyblock.bukkit.menu.@Nullable BorderWindow window) {
        this.borderWindow = window;
    }

    public void useActivityWindow(com.uxplima.uxmskyblock.bukkit.menu.@Nullable ActivityWindow window) {
        this.activityWindow = window;
    }

    public void usePlayableKinds(
            java.util.function.Predicate<com.uxplima.uxmskyblock.core.domain.preset.StarterPreset> playable) {
        this.playableKinds = java.util.Objects.requireNonNull(playable, "playable must not be null");
    }

    public void usePresets(
            com.uxplima.uxmskyblock.bukkit.config.PresetChoices choices,
            com.uxplima.uxmskyblock.bukkit.menu.@Nullable PresetList list) {
        this.presetChoices = java.util.Objects.requireNonNull(choices, "choices must not be null");
        this.presetList = list;
    }

    public void useBankMoved(java.util.function.BiConsumer<org.bukkit.entity.Player, String> moved) {
        this.bankMoved = java.util.Objects.requireNonNull(moved, "moved must not be null");
    }

    public void useHomeList(com.uxplima.uxmskyblock.bukkit.menu.@Nullable HomeList homeList) {
        this.homeList = homeList;
    }

    public void useTopList(com.uxplima.uxmskyblock.bukkit.menu.@Nullable TopList topList) {
        this.topList = topList;
    }

    public void setWarpBrowseMenu(com.uxplima.uxmskyblock.bukkit.menu.@Nullable IslandWarpBrowseMenu warpBrowseMenu) {
        this.warpBrowseMenu = warpBrowseMenu;
    }

    public void setSocialService(@Nullable IslandSocialService socialService) {
        this.socialService = socialService;
    }

    public void setAllianceService(@Nullable IslandAllianceService allianceService) {
        this.allianceService = allianceService;
    }

    public void useMarkerSynchroniser(@Nullable IslandMarkerSynchroniser markerSynchroniser) {
        this.markerSynchroniser = markerSynchroniser;
    }

    public void setMissionService(@Nullable IslandMissionService missionService) {
        this.missionService = missionService;
    }

    public void setRewardInboxService(@Nullable RewardInboxService rewardInboxService) {
        this.rewardInboxService = rewardInboxService;
    }

    public void setBackupService(@Nullable BackupService backupService) {
        this.backupService = backupService;
    }

    public void setBackupBucket(@Nullable StorageBucket backupBucket) {
        this.backupBucket = backupBucket;
    }

    public void setIslandBackupService(@Nullable IslandBackupService islandBackupService) {
        this.islandBackupService = islandBackupService;
    }

    public void setDatabaseBackupService(
            com.uxplima.uxmskyblock.core.application.backup.@Nullable DatabaseDisasterBackupService service) {
        this.databaseBackupService = service;
    }

    public void setMembershipService(@Nullable IslandMembershipService membershipService) {
        this.membershipService = membershipService;
    }

    public void setSeasonService(@Nullable IslandSeasonService seasonService) {
        this.seasonService = seasonService;
    }

    public void useSchematics(
            java.util.function.Supplier<com.uxplima.uxmskyblock.bukkit.schematic.@Nullable IslandSchematics>
                    schematics) {
        this.schematics = java.util.Objects.requireNonNull(schematics, "schematics must not be null");
    }

    public void setHealthChecks(
            java.util.function.Supplier<java.util.List<com.uxplima.uxmlib.health.HealthCheck>> healthChecks) {
        this.healthChecks = java.util.Objects.requireNonNull(healthChecks, "healthChecks must not be null");
    }

    public void setReloader(@Nullable SkyblockReloader reloader) {
        this.reloader = reloader;
    }

    public @Nullable BackupService backupService() {
        return backupService;
    }

    public void useChunkBlock(com.uxplima.uxmskyblock.bukkit.chunkblock.@Nullable ChunkBlockPanel panel) {
        modes.useChunkBlock(panel);
    }

    public void useBrixGallery(com.uxplima.uxmskyblock.bukkit.brix.@Nullable BrixGallery gallery) {
        modes.useBrixGallery(gallery);
    }

    public void useBlockValues(com.uxplima.uxmskyblock.bukkit.worth.@Nullable BlockValues values) {
        modes.useBlockValues(values);
    }

    public void useVisitFees(com.uxplima.uxmskyblock.bukkit.visitor.@Nullable VisitFees fees) {
        modes.useVisitFees(fees);
    }

    public void useIslandFly(com.uxplima.uxmskyblock.bukkit.fly.@Nullable IslandFly fly) {
        modes.useIslandFly(fly);
    }

    public void useBrixContests(com.uxplima.uxmskyblock.bukkit.brix.@Nullable BrixContestPlay contests) {
        modes.useBrixContests(contests);
    }

    public void usePlotReset(com.uxplima.uxmskyblock.bukkit.brix.@Nullable PlotReset reset) {
        modes.usePlotReset(reset);
    }

    public void usePlotSky(com.uxplima.uxmskyblock.bukkit.brix.@Nullable PlotSkyCommands sky) {
        modes.usePlotSky(sky);
    }

    public void useParkourCourses(com.uxplima.uxmskyblock.bukkit.parkour.@Nullable ParkourCourses courses) {
        modes.useParkourCourses(courses);
    }

    public void useParkourTagging(com.uxplima.uxmskyblock.bukkit.parkour.@Nullable ParkourTagging tagging) {
        modes.useParkourTagging(tagging);
    }

    public void useParkourBoard(com.uxplima.uxmskyblock.bukkit.parkour.@Nullable ParkourBoard board) {
        modes.useParkourBoard(board);
    }

    public void usePoseidonLore(com.uxplima.uxmskyblock.bukkit.poseidon.@Nullable PoseidonLore lore) {
        modes.usePoseidonLore(lore);
    }

    public void useHarbour(com.uxplima.uxmskyblock.bukkit.tradewinds.@Nullable Harbour harbour) {
        modes.useHarbour(harbour);
    }

    public void useBoxedShop(com.uxplima.uxmskyblock.bukkit.boxed.@Nullable BoxedShop shop) {
        modes.useBoxedShop(shop);
    }

    public void useBoarding(com.uxplima.uxmskyblock.bukkit.tradewinds.@Nullable Boarding boarding) {
        modes.useBoarding(boarding);
    }

    public void useContracts(com.uxplima.uxmskyblock.bukkit.tradewinds.@Nullable ContractDesk contracts) {
        modes.useContracts(contracts);
    }

    public void useCargoHolds(com.uxplima.uxmskyblock.bukkit.tradewinds.@Nullable CargoHolds holds) {
        modes.useCargoHolds(holds);
    }

    public void useTrades(com.uxplima.uxmskyblock.bukkit.trade.@Nullable Trades trades) {
        modes.useTrades(trades);
    }

    public void useOneBlock(com.uxplima.uxmskyblock.bukkit.oneblock.@Nullable OneBlockPanel panel) {
        modes.useOneBlock(panel);
    }

    com.uxplima.uxmskyblock.bukkit.visitor.@Nullable VisitFees visitFees() {
        return modes.visitFees();
    }
}
