package com.uxplima.uxmskyblock.bukkit.command;

final class CommandGroupBuilder {

    private final IslandCommandTree tree;

    CommandGroupBuilder(IslandCommandTree tree) {
        this.tree = java.util.Objects.requireNonNull(tree, "tree must not be null");
    }

    record CommandGroups(
            IslandBankCommands bankCommands,
            IslandChatCommands chatCommands,
            IslandAdminCommands adminCommands,
            IslandLifecycleCommands lifecycleCommands,
            IslandNavigationCommands navigationCommands,
            IslandProgressionCommands progressionCommands,
            IslandMechanicsCommands mechanicsCommands,
            IslandActivityCommands activityCommands,
            IslandHomeCommands homeCommands,
            IslandWarpCommands warpCommands,
            IslandSocialCommands socialCommands,
            IslandAllianceCommands allianceCommands,
            IslandRewardCommands rewardCommands,
            IslandFlagCommands flagCommands,
            IslandVisitorCommands visitorCommands,
            IslandMembershipCommands membershipCommands,
            IslandInfoCommands infoCommands,
            IslandSeasonCommands seasonCommands,
            IslandReloadCommands reloadCommands,
            IslandUpgradeCommands upgradeCommands,
            IslandShopCommands shopCommands,
            IslandTrustCommands trustCommands,
            IslandDoctorCommands doctorCommands,
            IslandSchematicCommands schematicCommands) {}

    CommandGroups build() {
        com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer effectPlayer =
                new com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer(tree.schedulerPort, tree.messages);

        IslandBankCommands bankCommands = new IslandBankCommands(
                tree.islandBankService,
                tree.islandLocationService,
                tree.economyBridge,
                tree.schedulerPort,
                tree.serverNodeId,
                () -> tree.bankruptcyService,
                tree.messages,
                tree.sessionCoordinator);

        bankCommands.useWindows(tree.windows);
        bankCommands.useMoved((player, currency) -> tree.bankMoved.accept(player, currency));

        IslandUpgradeCommands upgradeCommands = new IslandUpgradeCommands(
                () -> tree.features.upgradeService(),
                tree.islandLocationService,
                tree.schedulerPort,
                tree.serverNodeId,
                tree.messages,
                tree.sessionCoordinator);

        upgradeCommands.useWindows(tree.windows);
        upgradeCommands.useEffects(tree.interactionEffects, effectPlayer);
        upgradeCommands.afterPurchase(player -> {
            com.uxplima.uxmskyblock.bukkit.menu.IslandControlMenu menu = tree.features.controlMenu();
            if (menu != null) {
                menu.refresh(player, com.uxplima.uxmskyblock.bukkit.menu.IslandControlMenu.UPGRADES);
            }
        });

        IslandTrustCommands trustCommands = new IslandTrustCommands(
                () -> tree.features.temporaryAccessService(),
                tree.islandLocationService,
                tree.schedulerPort,
                () -> {
                    com.uxplima.uxmskyblock.bukkit.config.TemporaryAccessConfiguration configured =
                            tree.temporaryAccessConfiguration;
                    return configured != null
                            ? configured
                            : com.uxplima.uxmskyblock.bukkit.config.TemporaryAccessConfiguration.defaultConfiguration();
                },
                () -> {
                    com.uxplima.uxmskyblock.core.domain.access.CurrentNodeProcessIdentity identity =
                            tree.nodeProcessIdentity;
                    return identity != null
                            ? identity
                            : com.uxplima.uxmskyblock.core.domain.access.CurrentNodeProcessIdentity.create(
                                    tree.serverNodeId.value());
                },
                profileId -> {
                    com.uxplima.uxmskyblock.core.application.profile.ProfileTypes types = tree.profileTypes;
                    return types != null
                            ? types.of(profileId)
                            : com.uxplima.uxmskyblock.core.domain.profile.ProfileType.CLASSIC;
                },
                tree.messages,
                tree.sessionCoordinator);

        trustCommands.useNotifications(tree.notificationService);
        trustCommands.useActivityFeed(tree.activityFeedService);

        upgradeCommands.useActivityFeed(tree.activityFeedService);

        IslandShopCommands shopCommands = new IslandShopCommands(
                () -> tree.features.shopService(),
                () -> tree.features.shopMenu(),
                tree.islandLocationService,
                tree.schedulerPort,
                tree.serverNodeId,
                tree.messages,
                tree.sessionCoordinator);
        shopCommands.keepUnreturnedIn(() -> tree.rewardInboxService);

        IslandChatCommands chatCommands = new IslandChatCommands(
                () -> tree.features.chatService(), tree.schedulerPort, tree.messages, tree.sessionCoordinator);

        IslandAdminCommands adminCommands = new IslandAdminCommands(
                () -> tree.features.inactivityService(),
                () -> tree.features.freezeService(),
                () -> tree.restoreService,
                () -> tree.backupService,
                () -> tree.features.recycleService(),
                () -> tree.backupBucket,
                () -> tree.islandBackupService,
                tree.protectionListener,
                tree.islandLocationService,
                tree.sessionCoordinator,
                tree.schedulerPort,
                tree.worldName,
                tree.messages);
        adminCommands.useDatabaseBackup(() -> tree.databaseBackupService);

        IslandLifecycleCommands lifecycleCommands = new IslandLifecycleCommands(
                tree.createIslandUseCase,
                tree.islandLocationService,
                tree.presetCatalog,
                tree.schematicEngine,
                tree.protectionListener,
                tree.sessionCoordinator,
                tree.schedulerPort,
                tree.serverNodeId,
                tree.worldName,
                () -> tree.features.antiAbuseService(),
                () -> tree.features.recycleService(),
                () -> tree.features.resetMenu(),
                () -> tree.nameService,
                tree.messages);
        lifecycleCommands.useActivityFeed(tree.activityFeedService);
        lifecycleCommands.useNotifications(tree.notificationService);
        lifecycleCommands.useLifecycle(() -> tree.playerLifecycle);
        lifecycleCommands.useAntiAbuseRules(tree.antiAbuseConfiguration);
        lifecycleCommands.useEffects(tree.interactionEffects, effectPlayer);
        lifecycleCommands.usePresetChoices(() -> tree.presetChoices, () -> tree.presetList);
        lifecycleCommands.usePlayableKinds(preset -> tree.playableKinds.test(preset));

        IslandNavigationCommands navigationCommands = new IslandNavigationCommands(
                tree.islandLocationService,
                tree.sessionCoordinator,
                tree.schedulerPort,
                tree.worldName,
                () -> tree.features.dimensionListener(),
                () -> tree.networkRouter,
                () -> tree.warpService,
                () -> tree.allianceService,
                tree.messages);
        navigationCommands.useVisitFees(tree::visitFees);

        IslandProgressionCommands progressionCommands = new IslandProgressionCommands(
                tree.islandLocationService,
                tree.islandBankService,
                tree.islandLeaderboardService,
                tree.biomeModificationPort,
                tree.sessionCoordinator,
                tree.schedulerPort,
                () -> tree.features.worthService(),
                () -> tree.missionService,
                tree.messages);

        progressionCommands.useWindows(tree.windows);
        progressionCommands.useTopList(() -> tree.topList);
        progressionCommands.useBiomeRules(tree.biomeConfiguration);
        progressionCommands.useRecalculationCooldown(tree.recalculationCooldown);
        progressionCommands.useLeaderboards(() -> tree.leaderboards);
        progressionCommands.useIslandNames(() -> tree.nameService);

        IslandMechanicsCommands mechanicsCommands = new IslandMechanicsCommands(
                tree.islandLocationService,
                tree.sessionCoordinator,
                tree.schedulerPort,
                () -> tree.features.limitService(),
                () -> tree.features.antiAbuseService(),
                () -> tree.features.boosterService(),
                () -> tree.features.boosterMenu(),
                () -> tree.features.missionsMenu(),
                () -> tree.features.boundaryService(),
                tree.messages);
        mechanicsCommands.useActivityFeed(tree.activityFeedService);
        mechanicsCommands.useBorderWindow(() -> tree.borderWindow);

        lifecycleCommands.useMarkerSynchroniser(tree.markerSynchroniser);

        IslandActivityCommands activityCommands = new IslandActivityCommands(
                () -> tree.activityFeedService,
                tree.islandLocationService,
                tree.schedulerPort,
                tree.messages,
                tree.sessionCoordinator);
        activityCommands.useWindow(() -> tree.activityWindow);
        activityCommands.useCurrencyNames(id -> tree.economyBridge
                .wallets()
                .flatMap(wallets -> wallets.currency(id))
                .map(kept -> kept.spec().displayName()));

        IslandHomeCommands homeCommands = new IslandHomeCommands(
                () -> tree.homeService,
                tree.islandLocationService,
                tree.schedulerPort,
                tree.homeConfiguration,
                tree.messages,
                tree.sessionCoordinator);

        homeCommands.useWindows(tree.windows);
        homeCommands.useHomeList(() -> tree.homeList);
        homeCommands.useGameModes(profile -> tree.gameModes.apply(profile));

        IslandWarpCommands warpCommands = new IslandWarpCommands(
                () -> tree.warpService,
                tree.islandLocationService,
                tree.schedulerPort,
                tree.messages,
                tree.sessionCoordinator);
        warpCommands.useActivityFeed(tree.activityFeedService);
        warpCommands.useBrowseMenu(tree.warpBrowseMenu);

        IslandSocialCommands socialCommands = new IslandSocialCommands(
                () -> tree.socialService,
                tree.protectionListener.spatialIndex(),
                tree.islandLocationService,
                tree.schedulerPort,
                tree.messages,
                tree.sessionCoordinator);
        socialCommands.useIslandNames(() -> tree.nameService);
        socialCommands.useWindows(() -> tree.socialWindows);

        IslandAllianceCommands allianceCommands = new IslandAllianceCommands(
                () -> tree.allianceService,
                tree.islandLocationService,
                tree.schedulerPort,
                tree.messages,
                tree.sessionCoordinator);
        allianceCommands.useIslandNames(() -> tree.nameService);
        allianceCommands.useWindows(() -> tree.socialWindows);

        IslandRewardCommands rewardCommands = new IslandRewardCommands(
                () -> tree.rewardInboxService, tree.schedulerPort, tree.messages, tree.sessionCoordinator);

        IslandFlagCommands flagCommands = new IslandFlagCommands(
                tree.flagService,
                tree.islandLocationService,
                tree.schedulerPort,
                tree.messages,
                tree.sessionCoordinator);
        flagCommands.afterChange(player -> {
            com.uxplima.uxmskyblock.bukkit.menu.IslandControlMenu menu = tree.features.controlMenu();
            if (menu != null) {
                menu.refresh(player, com.uxplima.uxmskyblock.bukkit.menu.IslandControlMenu.SETTINGS);
            }
        });

        IslandVisitorCommands visitorCommands = new IslandVisitorCommands(
                () -> tree.warpService,
                tree.flagService,
                tree.islandLocationService,
                tree.schedulerPort,
                tree.messages,
                tree.sessionCoordinator);

        IslandMembershipCommands membershipCommands = new IslandMembershipCommands(
                () -> tree.membershipService,
                tree.islandLocationService,
                tree.schedulerPort,
                tree.messages,
                tree.sessionCoordinator);
        membershipCommands.useWindows(tree.windows);
        membershipCommands.useNotifications(tree.notificationService);
        membershipCommands.useLifecycle(() -> tree.playerLifecycle);
        membershipCommands.useActivityFeed(tree.activityFeedService);
        membershipCommands.useCoopHoppingLock(tree.antiAbuseService(), tree.antiAbuseConfiguration);
        membershipCommands.useEffects(tree.interactionEffects, effectPlayer);
        membershipCommands.useRoleShaper(() -> tree.roleShaper, () -> tree.roleConfiguration);

        IslandInfoCommands infoCommands = new IslandInfoCommands(
                tree.islandLocationService,
                () -> tree.nameService,
                () -> tree.features.boosterService(),
                tree.schedulerPort,
                tree.messages,
                tree.sessionCoordinator);

        IslandSeasonCommands seasonCommands =
                new IslandSeasonCommands(() -> tree.seasonService, tree.schedulerPort, tree.messages);

        IslandReloadCommands reloadCommands =
                new IslandReloadCommands(() -> tree.reloader, tree.schedulerPort, tree.messages);

        return new CommandGroups(
                bankCommands,
                chatCommands,
                adminCommands,
                lifecycleCommands,
                navigationCommands,
                progressionCommands,
                mechanicsCommands,
                activityCommands,
                homeCommands,
                warpCommands,
                socialCommands,
                allianceCommands,
                rewardCommands,
                flagCommands,
                visitorCommands,
                membershipCommands,
                infoCommands,
                seasonCommands,
                reloadCommands,
                upgradeCommands,
                shopCommands,
                trustCommands,
                new IslandDoctorCommands(() -> tree.healthChecks.get(), tree.schedulerPort, tree.messages),
                new IslandSchematicCommands(() -> tree.schematics.get(), tree.schedulerPort, tree.messages));
    }
}
