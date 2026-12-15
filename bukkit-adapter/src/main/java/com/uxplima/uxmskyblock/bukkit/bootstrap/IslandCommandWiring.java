package com.uxplima.uxmskyblock.bukkit.bootstrap;

import org.bukkit.plugin.java.JavaPlugin;

import com.uxplima.uxmskyblock.bukkit.command.IslandCommandTree;
import com.uxplima.uxmskyblock.bukkit.command.IslandFeatures;
import com.uxplima.uxmskyblock.bukkit.health.SkyblockHealth;
import com.uxplima.uxmskyblock.bukkit.world.IslandWorldCheck;
import com.uxplima.uxmskyblock.core.application.flag.IslandFlagService;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import com.uxplima.uxmskyblock.persistence.bootstrap.PersistenceBootstrap;

final class IslandCommandWiring {

    private IslandCommandWiring() {}

    static long levelOf(
            GameplayWiring gameplay,
            com.uxplima.uxmskyblock.core.domain.identity.IslandId islandId,
            com.uxplima.uxmskyblock.core.domain.identity.ProfileId profile) {
        var worth = gameplay.worthService();
        if (worth == null) {
            return 0;
        }
        var missions = gameplay.missionService();
        int finished = missions == null ? 0 : missions.countCompleted(islandId, profile);
        long bank = gameplay.bankService().getBalanceMinorUnits(profile).orElse(0L);
        return worth.calculateScore(islandId, finished, bank).calculatedLevel();
    }

    static IslandCommandTree build(
            IntegrationWiring integration,
            JavaPlugin plugin,
            ConfigurationWiring config,
            PersistenceBootstrap persistence,
            AuthorityWiring authority,
            GameplayWiring gameplay,
            Housekeeping housekeeping) {
        ServerNodeId serverNodeId = config.nodeConfig().nodeId();
        String worldName = config.nodeConfig().worldName();
        IslandCommandTree tree = new IslandCommandTree(
                gameplay.createIslandUseCase(),
                gameplay.locationService(),
                new IslandFlagService(persistence.islandStoragePort(), persistence.islandMutationLock()),
                gameplay.bankService(),
                persistence.islandUpgradeStoragePort(),
                gameplay.leaderboardService(),
                gameplay.biomeAdapter(),
                gameplay.presetCatalog(),
                gameplay.schematicEngine(),
                gameplay.protectionListener(),
                authority.sessionCoordinator(),
                gameplay.scheduler(),
                integration.messages(),
                config.homeConfig(),
                serverNodeId,
                worldName,
                integration.economyBridge(),
                IslandFeatures.builder()
                        .controlMenu(integration.controlMenu())
                        .chatService(gameplay.chatService())
                        .inactivityService(gameplay.inactivityService())
                        .freezeService(gameplay.freezeService())
                        .missionsMenu(gameplay.missionsMenu())
                        .boundaryService(gameplay.boundaryService())
                        .recycleService(gameplay.recycleService())
                        .resetMenu(gameplay.resetConfirmationMenu())
                        .worthService(gameplay.worthService())
                        .dimensionListener(gameplay.dimensionListener())
                        .limitService(gameplay.limitService())
                        .antiAbuseService(gameplay.antiAbuseService())
                        .boosterService(gameplay.boosterService())
                        .boosterMenu(gameplay.boosterMenu())
                        .upgradeService(gameplay.upgradeService())
                        .shopService(gameplay.shopService())
                        .shopMenu(gameplay.shopMenu())
                        .temporaryAccessService(
                                config.moduleSettings().isModuleEnabled("temporary-access")
                                        ? gameplay.temporaryAccessService()
                                        : null)
                        .build());
        integration
                .messages()
                .players()
                .ifPresent(
                        players -> tree.useLanguage(new com.uxplima.uxmskyblock.bukkit.command.IslandLanguageCommands(
                                integration.messages(), players)));
        SkyblockMenuVerbs.register(integration.menuEngine(), integration.messages(), tree::typed);
        var roleWindows = new com.uxplima.uxmskyblock.bukkit.menu.RoleWindows(
                integration.menuEngine(),
                integration.messages(),
                authority.sessionCoordinator()::activeProfile,
                gameplay.locationService(),
                gameplay.scheduler(),
                tree::typed);
        roleWindows.register();
        tree.windows().useRoles(roleWindows::openRoles);
        gameplay.membershipService().whenRolesChanged(roleWindows::rolesChanged);
        tree.useRoleShaper(
                new com.uxplima.uxmskyblock.core.application.membership.IslandRoleShaper(
                        persistence.islandStoragePort(),
                        persistence.islandMutationLock(),
                        gameplay.membershipService()::rolesChangedOn),
                config.roleConfig());
        var economy = integration.economyBridge();
        com.uxplima.uxmskyblock.bukkit.i18n.MoneyText.use(com.uxplima.uxmskyblock.bukkit.i18n.MoneyText.writer(
                config.bankConfig().money().format(),
                amount -> economy.isEconomyAvailable() ? economy.format(amount) : null));
        var bankCurrencies = new com.uxplima.uxmskyblock.bukkit.menu.BankCurrencyList(
                integration.messages(),
                () -> config.bankConfig().money(),
                () -> economy.wallets()
                        .map(wallets -> wallets.currencies().stream()
                                .map(com.uxplima.uxmskyblock.bukkit.integration.economy.BankWallets.Kept::spec)
                                .toList())
                        .orElse(java.util.List.of()),
                tree::typed);
        bankCurrencies.useCarried((player, id) -> com.uxplima.uxmskyblock.bukkit.menu.BankCurrencyList.MONEY.equals(id)
                ? java.util.Optional.of(
                        economy.isEconomyAvailable()
                                ? com.uxplima.uxmskyblock.bukkit.i18n.MoneyText.of(
                                        Math.round(economy.balance(org.bukkit.Bukkit.getOfflinePlayer(player)) * 100.0))
                                : com.uxplima.uxmskyblock.bukkit.i18n.MoneyText.of(0))
                : economy.wallets()
                        .flatMap(wallets -> wallets.carried(player, id))
                        .map(String::valueOf));
        bankCurrencies.useControl(integration.controlMenu());
        bankCurrencies.register(integration.menuEngine());
        integration.controlMenu().useCarried(bankCurrencies::carriedBy);
        tree.useBankMoved(bankCurrencies::moved);
        var borderWindow =
                new com.uxplima.uxmskyblock.bukkit.menu.BorderWindow(integration.messages(), gameplay::boundaryService);
        borderWindow.useMenuEngine(integration.menuEngine());
        var islandStore = persistence.islandStoragePort();
        borderWindow.useEdges(
                gameplay.islandEdges(),
                player -> authority
                        .sessionCoordinator()
                        .activeProfile(player)
                        .flatMap(profile -> islandStore
                                .findIslandIdByProfileId(profile)
                                .flatMap(islandStore::findIslandById)
                                .map(island -> new com.uxplima.uxmskyblock.bukkit.menu.BorderWindow.Own(
                                        island.id(),
                                        island.isOwner(profile)
                                                || island.hasPermission(
                                                        profile,
                                                        com.uxplima.uxmskyblock.core.domain.island.IslandPermission
                                                                .SETTINGS_MODIFY)))),
                gameplay.scheduler());
        tree.useBorderWindow(borderWindow);
        var homeList = new com.uxplima.uxmskyblock.bukkit.menu.HomeList(tree::typed);
        homeList.useMenuEngine(integration.menuEngine());
        tree.useHomeList(homeList);
        var topList = new com.uxplima.uxmskyblock.bukkit.menu.TopList(tree::typed);
        topList.useMenuEngine(integration.menuEngine());
        tree.useTopList(topList);
        var socialWindows = new com.uxplima.uxmskyblock.bukkit.menu.SocialWindows(integration.messages(), tree::typed);
        socialWindows.useMenuEngine(integration.menuEngine());
        tree.useSocialWindows(socialWindows);
        var activityWindow = new com.uxplima.uxmskyblock.bukkit.menu.ActivityWindow(integration.messages());
        activityWindow.useMenuEngine(integration.menuEngine());
        authority.sessionCoordinator().whenProfileLeft((player, left) -> activityWindow.forget(player.getUniqueId()));
        if (plugin.getServer() != null) {
            plugin.getServer().getPluginManager().registerEvents(activityWindow, plugin);
        }
        tree.useActivityWindow(activityWindow);
        com.uxplima.uxmskyblock.bukkit.config.PresetChoices choices = gameplay.presetChoices();
        var worlds = com.uxplima.uxmskyblock.bukkit.world.PresetWorlds.ofServer(worldName);
        java.util.function.Predicate<com.uxplima.uxmskyblock.core.domain.preset.StarterPreset> offered =
                preset -> choices.offers(preset) && worlds.playable(preset);
        var presetList = new com.uxplima.uxmskyblock.bukkit.menu.PresetList(
                integration.messages(),
                () -> gameplay.presetCatalog().allPresets().stream()
                        .filter(offered)
                        .toList(),
                () -> choices,
                tree::typed);
        tree.usePlayableKinds(offered);
        presetList.useMenuEngine(integration.menuEngine());
        com.uxplima.uxmskyblock.bukkit.schematic.StarterSchematicEngine starts = gameplay.schematicEngine();
        var previews = new com.uxplima.uxmskyblock.bukkit.preview.PresetPreviews(
                choices::preview,
                () -> gameplay.presetCatalog().allPresets().stream()
                        .filter(offered)
                        .toList(),
                org.bukkit.Bukkit::getWorld,
                () -> worldName,
                () -> org.bukkit.Bukkit.getWorlds().isEmpty()
                        ? null
                        : org.bukkit.Bukkit.getWorlds().getFirst().getSpawnLocation(),
                (preset, world, x, y, z) -> starts.build(
                        new com.uxplima.uxmskyblock.bukkit.schematic.IslandStart(
                                world,
                                com.uxplima.uxmskyblock.core.domain.identity.IslandId.of(
                                        java.util.UUID.nameUUIDFromBytes(("preview:" + preset.id())
                                                .getBytes(java.nio.charset.StandardCharsets.UTF_8))),
                                x,
                                y,
                                z,
                                preset),
                        java.util.List.of(com.uxplima.uxmskyblock.core.domain.preset.StarterPreset.PLATFORM)),
                gameplay.scheduler(),
                integration.messages(),
                java.time.Clock.systemUTC());
        presetList.usePreviews(previews, integration.bedrockFormService(), gameplay.scheduler());
        if (plugin.getServer() != null) {
            plugin.getServer().getPluginManager().registerEvents(previews, plugin);
        }
        tree.usePresets(choices, presetList);
        integration.controlMenu().useNoIsland(player -> {
            switch (choices.whenNoIsland()) {
                case MENU -> {
                    if (!presetList.show(player)) {
                        player.performCommand(tree.typed("create"));
                    }
                }
                case CREATE ->
                    player.performCommand(tree.typed(
                            "create " + gameplay.presetCatalog().defaultPreset().id()));
                case HELP -> player.performCommand(tree.typed("help"));
            }
        });
        new com.uxplima.uxmskyblock.bukkit.menu.MemberList(
                        integration.messages(),
                        authority.sessionCoordinator()::activeProfile,
                        gameplay.locationService(),
                        gameplay.membershipService(),
                        java.time.Clock.systemUTC())
                .register(integration.menuEngine().bindings(), roleWindows::pickRole);
        tree.useTemporaryAccess(
                config.temporaryAccessConfig(), authority.nodeProcessIdentity(), authority.profileTypes());
        tree.useNotifications(gameplay.notificationService());
        tree.useActivityFeed(gameplay.activityFeedService());
        housekeeping.tellTheFeedWhenAMissionFinishes(gameplay);
        tree.setBankruptcyService(gameplay.bankruptcyService());
        tree.setHomeService(gameplay.homeService());
        tree.setVaultWindow(gameplay.vaultWindow());
        tree.useLifecycle(gameplay.playerLifecycle());
        tree.useGameModes(gameplay.gameModeHierarchyService()::modeOf);
        tree.useLeaderboards(gameplay.leaderboardMetrics());
        tree.useModeAdmin(ModeCommandParts.modeAdmin(config, gameplay, authority, integration.messages()));
        var oneBlockPanel = gameplay.oneBlockWiring().panel(integration.menuEngine());
        var bridge = integration.economyBridge();
        var purse = new com.uxplima.uxmskyblock.bukkit.chunkblock.PlayerChunkPurse(
                new com.uxplima.uxmskyblock.bukkit.chunkblock.PlayerChunkPurse.Money() {
                    @Override
                    public double balance(org.bukkit.entity.Player player) {
                        return bridge.balance(player);
                    }

                    @Override
                    public boolean withdraw(org.bukkit.entity.Player player, double amount) {
                        return bridge.withdrawWallet(player, amount);
                    }

                    @Override
                    public boolean deposit(org.bukkit.entity.Player player, double amount) {
                        return bridge.depositWallet(player, amount);
                    }
                },
                id -> bridge.wallets().flatMap(wallets -> wallets.currency(id)));
        gameplay.oneBlockWiring()
                .useGates(
                        gameplay.scheduler(),
                        integration.messages(),
                        purse,
                        persistence.islandBankPort(),
                        gameplay.bankService(),
                        gameplay.accessService(),
                        authority.sessionCoordinator()::activeProfile,
                        (islandId, profile) -> levelOf(gameplay, islandId, profile),
                        config.nodeConfig().nodeId());
        var chunkBlockPanel = ModeCommandParts.chunkBlock(config, persistence, authority, gameplay, integration);
        tree.useChunkBlock(chunkBlockPanel);
        integration.placeholderExpansion().useChunkBlock(chunkBlockPanel);
        tree.useOneBlock(oneBlockPanel);
        if (gameplay.parkourWiring().enabled()) {
            tree.useParkourBoard(gameplay.parkourWiring().board());
            tree.useParkourTagging(gameplay.parkourWiring().tagging());
            gameplay.parkourWiring().courses().useMenuEngine(integration.menuEngine());
            tree.useParkourCourses(gameplay.parkourWiring().courses());
        }
        if (gameplay.brixWiring().enabled()) {
            tree.usePlotSky(gameplay.brixWiring().skyCommands());
            tree.usePlotReset(gameplay.brixWiring().reset());
            tree.useBrixContests(gameplay.brixWiring().contests());
            gameplay.brixWiring().gallery().useMenuEngine(integration.menuEngine());
            tree.useBrixGallery(gameplay.brixWiring().gallery());
        }
        if (gameplay.poseidonWiring().enabled()) {
            var forms = integration.bedrockFormService();
            com.uxplima.uxmskyblock.bukkit.poseidon.PoseidonLore lore =
                    new com.uxplima.uxmskyblock.bukkit.poseidon.PoseidonLore(
                            integration.messages(),
                            gameplay.scheduler(),
                            authority.sessionCoordinator()::activeProfile,
                            gameplay.gameModeHierarchyService()::modeOf,
                            forms::isBedrock,
                            forms.screen(),
                            org.bukkit.entity.Player::openBook);
            lore.follow(new com.uxplima.uxmskyblock.bukkit.poseidon.PoseidonLore.Story(
                    config.poseidonConfig().chapters(),
                    profile -> persistence
                            .islandStoragePort()
                            .findIslandIdByProfileId(profile)
                            .map(island -> gameplay.missionService().findAllProgress(island, profile).values().stream()
                                    .filter(com.uxplima.uxmskyblock.core.domain.mission.MissionProgress::completed)
                                    .map(progress -> progress.missionId().value())
                                    .collect(java.util.stream.Collectors.toUnmodifiableSet()))
                            .orElse(java.util.Set.of()),
                    mission -> gameplay.missionService()
                            .findMission(com.uxplima.uxmskyblock.core.domain.mission.MissionId.of(mission))
                            .map(com.uxplima.uxmskyblock.core.domain.mission.MissionDefinition::displayName)));
            tree.usePoseidonLore(lore);
        }
        integration.placeholderExpansion().useOneBlock(oneBlockPanel);
        if (gameplay.tradeWindsWiring().enabled()) {
            tree.useCargoHolds(gameplay.tradeWindsWiring().holds());
            gameplay.tradeWindsWiring().harbour().useForms(integration.bedrockFormService());
            gameplay.tradeWindsWiring().harbour().useMenuEngine(integration.menuEngine());
            gameplay.tradeWindsWiring().holds().useMenuEngine(integration.menuEngine());
            tree.useHarbour(gameplay.tradeWindsWiring().harbour());
            gameplay.tradeWindsWiring().contracts().useMenuEngine(integration.menuEngine());
            tree.useContracts(gameplay.tradeWindsWiring().contracts());
            tree.useBoarding(gameplay.tradeWindsWiring().boarding());
        }
        if (gameplay.boxedWiring().enabled()) {
            tree.useBoxedShop(gameplay.boxedWiring()
                    .shop(
                            new com.uxplima.uxmskyblock.bukkit.requirement.LinePayment(
                                    gameplay.scheduler(),
                                    purse,
                                    new com.uxplima.uxmskyblock.bukkit.requirement.BankFunds(
                                            persistence.islandBankPort(),
                                            gameplay.bankService(),
                                            gameplay.accessService(),
                                            authority.sessionCoordinator()::activeProfile,
                                            config.nodeConfig().nodeId(),
                                            "Boxed growth"),
                                    (island, player) -> authority
                                            .sessionCoordinator()
                                            .activeProfile(player.getUniqueId())
                                            .map(profile -> levelOf(gameplay, island.id(), profile))
                                            .orElse(0L)),
                            authority.sessionCoordinator()::activeProfile,
                            persistence.islandStoragePort()::findIslandById,
                            integration.messages()));
        }
        if (gameplay.tradeWiring().enabled()) {
            tree.useTrades(gameplay.tradeWiring().trades());
        }
        tree.setActivityFeedService(gameplay.activityFeedService());
        tree.setNameService(gameplay.islandNameService());
        tree.setNetworkRouter(integration.networkRouter());
        tree.setRestoreService(gameplay.islandRestoreService());
        tree.setBackupService(gameplay.backupService());
        tree.setBackupBucket(gameplay.backupBucket());
        tree.setIslandBackupService(gameplay.islandBackupService());
        tree.setDatabaseBackupService(gameplay.databaseBackupService());
        tree.setMembershipService(gameplay.membershipService());
        tree.setSeasonService(gameplay.seasonService());
        java.util.List<SkyblockReloader.Rereads> modes =
                gameplay.oneBlockWiring().enabled()
                        ? java.util.List.of(gameplay.oneBlockWiring()::reload)
                        : java.util.List.of();
        tree.setReloader(new SkyblockReloader(
                integration.messages().provider(), config.dataDir(), integration.menuEngine(), modes));
        String islandWorld = config.nodeConfig().worldName();
        java.util.List<com.uxplima.uxmlib.health.HealthCheck> checks = java.util.List.of(
                SkyblockHealth.storage(persistence::databaseAnswers),
                SkyblockHealth.windows(
                        () -> integration.menuEngine().loadedSpecs().size()),
                SkyblockHealth.placeholders(
                        () -> integration.placeholderExpansion().isPublished()),
                SkyblockHealth.islandWorld(
                        () -> IslandWorldCheck.warningFor(
                                islandWorld, plugin.getServer().getWorld(islandWorld), plugin.getName()),
                        () -> plugin.getServer().getWorld(islandWorld) != null),
                SkyblockHealth.economy(() -> integration.economyBridge().isEconomyAvailable()));
        tree.setHealthChecks(() -> checks);
        tree.useSchematics(gameplay::islandSchematics);
        tree.setWarpService(gameplay.warpService());
        tree.setWarpBrowseMenu(gameplay.warpBrowseMenu());
        tree.setBiomeConfiguration(config.biomeConfig());
        tree.setRecalculationCooldown(config.levelConfig().recalculationCooldown());
        tree.setAntiAbuseConfiguration(config.antiAbuseConfig());
        tree.setInteractionEffects(config.effectsConfig());
        tree.setSocialService(gameplay.socialService());
        tree.setAllianceService(gameplay.allianceService());
        tree.setRewardInboxService(gameplay.rewardInboxService());
        tree.useMarkerSynchroniser(integration.markerSynchroniser());
        tree.setMissionService(gameplay.missionService());
        tree.useIslandFly(gameplay.islandFly());
        tree.useVisitFees(ModeCommandParts.visitFees(integration, config, persistence, gameplay, serverNodeId));
        if (config.moduleSettings().isModuleEnabled("worth")) {
            var wallet = integration.economyBridge();
            var values = new com.uxplima.uxmskyblock.bukkit.worth.BlockValues(
                    config::levelConfig, minorUnits -> wallet.format(minorUnits / 100.0), config.messages());
            values.useMenuEngine(integration.menuEngine());
            tree.useBlockValues(values);
        }
        return tree;
    }
}
