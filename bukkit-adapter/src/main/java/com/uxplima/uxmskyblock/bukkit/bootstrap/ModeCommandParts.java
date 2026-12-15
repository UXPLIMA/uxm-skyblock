package com.uxplima.uxmskyblock.bukkit.bootstrap;

import com.uxplima.uxmskyblock.core.application.visit.IslandVisitFeeService;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import com.uxplima.uxmskyblock.persistence.bootstrap.PersistenceBootstrap;

final class ModeCommandParts {

    private ModeCommandParts() {}

    static com.uxplima.uxmskyblock.bukkit.command.ModeAdminCommands modeAdmin(
            ConfigurationWiring config,
            GameplayWiring gameplay,
            AuthorityWiring authority,
            com.uxplima.uxmskyblock.bukkit.i18n.Messages messages) {
        java.util.List<com.uxplima.uxmskyblock.bukkit.command.ModeAdminCommands.Mode> modes =
                new java.util.ArrayList<>();
        if (gameplay.oneBlockWiring().enabled()) {
            modes.add(new com.uxplima.uxmskyblock.bukkit.oneblock.OneBlockAdmin(
                    gameplay.oneBlockWiring().service(),
                    gameplay.oneBlockWiring().draws(),
                    gameplay.oneBlockWiring().biomes()));
        }
        if (gameplay.chunkBlockWiring().enabled()) {
            modes.add(new com.uxplima.uxmskyblock.bukkit.chunkblock.ChunkBlockAdmin(
                    gameplay.chunkBlockWiring().service()));
        }
        if (gameplay.tradeWindsWiring().enabled()) {
            modes.add(new com.uxplima.uxmskyblock.bukkit.tradewinds.TradeWindsAdmin(
                    gameplay.tradeWindsWiring().market(),
                    gameplay.tradeWindsWiring().service(),
                    gameplay.tradeWindsWiring().config()));
        }
        if (gameplay.strangerRealmsWiring().enabled()) {
            modes.add(gameplay.strangerRealmsWiring().admin());
        }
        if (gameplay.parkourWiring().enabled()) {
            modes.add(new com.uxplima.uxmskyblock.bukkit.parkour.ParkourAdmin(
                            gameplay.parkourWiring().service(),
                            name -> java.util.Optional.ofNullable(org.bukkit.Bukkit.getOfflinePlayerIfCached(name))
                                    .map(org.bukkit.OfflinePlayer::getUniqueId))
                    .seasons(gameplay.parkourWiring().seasons()));
        }
        if (gameplay.brixWiring().enabled()) {
            modes.add(new com.uxplima.uxmskyblock.bukkit.brix.BrixAdmin(
                    gameplay.brixWiring().contests()));
        }
        if (gameplay.topDisplays() != null) {
            modes.add(new com.uxplima.uxmskyblock.bukkit.top.TopAdmin(
                    java.util.Objects.requireNonNull(gameplay.topDisplays())));
        }
        modes.add(new com.uxplima.uxmskyblock.bukkit.loot.LootAdmin(config::lootTables));
        if (gameplay.boxedWiring().enabled()) {
            modes.add(new com.uxplima.uxmskyblock.bukkit.boxed.BoxedAdmin(
                    gameplay.boxedWiring().service(), gameplay.boxedWiring().edgeMover()));
        }
        return new com.uxplima.uxmskyblock.bukkit.command.ModeAdminCommands(
                modes, gameplay.locationService(), authority.sessionCoordinator(), gameplay.scheduler(), messages);
    }

    static com.uxplima.uxmskyblock.bukkit.visitor.VisitFees visitFees(
            IntegrationWiring integration,
            ConfigurationWiring config,
            PersistenceBootstrap persistence,
            GameplayWiring gameplay,
            ServerNodeId serverNodeId) {
        var economy = integration.economyBridge();
        var bank = gameplay.bankService();
        var locations = gameplay.locationService();
        return new com.uxplima.uxmskyblock.bukkit.visitor.VisitFees(
                new IslandVisitFeeService(persistence.visitFeeStoragePort(), gameplay.accessService()),
                locations::findIsland,
                locations::findIslandId,
                new com.uxplima.uxmskyblock.bukkit.visitor.VisitFees.Wallet() {
                    @Override
                    public boolean available() {
                        return economy.isEconomyAvailable();
                    }

                    @Override
                    public boolean take(org.bukkit.entity.Player player, double amount) {
                        return economy.withdrawWallet(player, amount);
                    }

                    @Override
                    public boolean give(org.bukkit.entity.Player player, double amount) {
                        return economy.depositWallet(player, amount);
                    }

                    @Override
                    public String format(double amount) {
                        return economy.format(amount);
                    }
                },
                (island, payer, minorUnits) -> com.uxplima.uxmskyblock.core.application.bank.IslandBankService.landed(
                        bank.depositToIsland(island, payer, minorUnits, "Visit fee", serverNodeId)),
                () -> config.visitorsConfig().mostFee(),
                gameplay.scheduler(),
                config.messages(),
                java.time.Clock.systemUTC());
    }

    static com.uxplima.uxmskyblock.bukkit.chunkblock.@org.jspecify.annotations.Nullable ChunkBlockPanel chunkBlock(
            ConfigurationWiring config,
            PersistenceBootstrap persistence,
            AuthorityWiring authority,
            GameplayWiring gameplay,
            IntegrationWiring integration) {
        var chunkBlockPanel = gameplay.chunkBlockWiring()
                .panel(
                        integration.menuEngine(),
                        persistence.islandStoragePort(),
                        gameplay.scheduler(),
                        integration.messages(),
                        authority.sessionCoordinator()::activeProfile,
                        (islandId, profile) -> IslandCommandWiring.levelOf(gameplay, islandId, profile));
        if (chunkBlockPanel != null) {
            var purchase = gameplay.chunkBlockWiring()
                    .purchase(
                            persistence,
                            gameplay.bankService(),
                            integration.economyBridge(),
                            gameplay.accessService(),
                            gameplay.scheduler(),
                            integration.messages(),
                            authority.sessionCoordinator()::activeProfile,
                            (islandId, profile) -> IslandCommandWiring.levelOf(gameplay, islandId, profile),
                            config.nodeConfig().nodeId());
            chunkBlockPanel.usePurchase(purchase);
            var chunkWindow = new com.uxplima.uxmskyblock.bukkit.chunkblock.ChunkWindow(
                    purchase,
                    gameplay.chunkBlockWiring().service(),
                    persistence.islandStoragePort(),
                    gameplay.scheduler(),
                    integration.messages(),
                    id -> integration.economyBridge().wallets().flatMap(wallets -> wallets.currency(id)),
                    authority.sessionCoordinator()::activeProfile,
                    (islandId, profile) -> IslandCommandWiring.levelOf(gameplay, islandId, profile));
            chunkWindow.useMenuEngine(integration.menuEngine());
            chunkBlockPanel.useWindow(chunkWindow);
            gameplay.chunkBlockWiring().useWindow(chunkWindow);
            java.util.Map<String, com.uxplima.uxmskyblock.bukkit.chunkblock.ChunkBlockPanel> panels =
                    new java.util.HashMap<>();
            java.util.Map<String, com.uxplima.uxmskyblock.bukkit.chunkblock.ChunkWindow> windows =
                    new java.util.HashMap<>();
            for (ChunkBlockWiring.Web web : gameplay.chunkBlockWiring().dimensions()) {
                var panelThere = new com.uxplima.uxmskyblock.bukkit.chunkblock.ChunkBlockPanel(
                        web.service(),
                        persistence.islandStoragePort(),
                        gameplay.scheduler(),
                        integration.messages(),
                        authority.sessionCoordinator()::activeProfile,
                        (islandId, profile) -> IslandCommandWiring.levelOf(gameplay, islandId, profile));
                panelThere.useMenuEngine(integration.menuEngine());
                var purchaseThere = gameplay.chunkBlockWiring()
                        .purchase(
                                web,
                                persistence,
                                gameplay.bankService(),
                                integration.economyBridge(),
                                gameplay.accessService(),
                                gameplay.scheduler(),
                                integration.messages(),
                                authority.sessionCoordinator()::activeProfile,
                                (islandId, profile) -> IslandCommandWiring.levelOf(gameplay, islandId, profile),
                                config.nodeConfig().nodeId());
                panelThere.usePurchase(purchaseThere);
                var windowThere = new com.uxplima.uxmskyblock.bukkit.chunkblock.ChunkWindow(
                        purchaseThere,
                        web.service(),
                        persistence.islandStoragePort(),
                        gameplay.scheduler(),
                        integration.messages(),
                        id -> integration.economyBridge().wallets().flatMap(wallets -> wallets.currency(id)),
                        authority.sessionCoordinator()::activeProfile,
                        (islandId, profile) -> IslandCommandWiring.levelOf(gameplay, islandId, profile));
                windowThere.drawWith(integration.menuEngine());
                panelThere.useWindow(windowThere);
                web.window().set(windowThere::show);
                panels.put(web.world(), panelThere);
                windows.put(web.world(), windowThere);
            }
            chunkBlockPanel.useElsewhere(world -> java.util.Optional.ofNullable(panels.get(world)));
            chunkWindow.useElsewhere(world -> java.util.Optional.ofNullable(windows.get(world)));
        }
        return chunkBlockPanel;
    }
}
