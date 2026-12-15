package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.bukkit.config.TradeWindsConfiguration;
import com.uxplima.uxmskyblock.bukkit.schematic.IslandStart;
import com.uxplima.uxmskyblock.bukkit.tradewinds.Boarding;
import com.uxplima.uxmskyblock.bukkit.tradewinds.CargoHoldListener;
import com.uxplima.uxmskyblock.bukkit.tradewinds.CargoHolds;
import com.uxplima.uxmskyblock.bukkit.tradewinds.ContractDesk;
import com.uxplima.uxmskyblock.bukkit.tradewinds.Crew;
import com.uxplima.uxmskyblock.bukkit.tradewinds.Harbour;
import com.uxplima.uxmskyblock.bukkit.tradewinds.HoldGoods;
import com.uxplima.uxmskyblock.bukkit.tradewinds.IslandBankMarket;
import com.uxplima.uxmskyblock.bukkit.tradewinds.SeaWatch;
import com.uxplima.uxmskyblock.bukkit.tradewinds.VesselStart;
import com.uxplima.uxmskyblock.core.application.gamemode.CreationActionProvider;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.application.tradewinds.CargoTransfer;
import com.uxplima.uxmskyblock.core.application.tradewinds.ContractBoard;
import com.uxplima.uxmskyblock.core.application.tradewinds.PortMarket;
import com.uxplima.uxmskyblock.core.application.tradewinds.SeaHazards;
import com.uxplima.uxmskyblock.core.application.tradewinds.VesselLease;
import com.uxplima.uxmskyblock.core.application.tradewinds.VesselService;
import com.uxplima.uxmskyblock.persistence.bootstrap.PersistenceBootstrap;

public final class TradeWindsWiring {

    private static final Logger LOGGER = Logger.getLogger(TradeWindsWiring.class.getName());

    private final TradeWindsConfiguration config;
    private final VesselService service;
    private final SchedulerPort scheduler;
    private final CargoHolds holds;
    private final PortMarket market;
    private final Harbour harbour;
    private final ContractDesk contracts;
    private final SeaWatch sea;
    private final Boarding boarding;
    private @org.jspecify.annotations.Nullable AutoCloseable watching;
    private @org.jspecify.annotations.Nullable AutoCloseable lateness;
    private @org.jspecify.annotations.Nullable AutoCloseable recovery;
    private final CargoHoldListener listener;
    private final com.uxplima.uxmskyblock.bukkit.inventory.HoldStillListener holdStill;

    public TradeWindsWiring(
            ConfigurationWiring configuration,
            PersistenceBootstrap persistence,
            AuthorityWiring authority,
            SchedulerPort scheduler,
            com.uxplima.uxmskyblock.bukkit.listener.IslandProtectionListener islands,
            com.uxplima.uxmskyblock.core.application.bank.IslandBankService bank) {
        this.config = Objects.requireNonNull(configuration.tradeWindsConfig(), "tradeWindsConfig must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.service = new VesselService(persistence.vesselsPort());
        com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator coordinator = authority.sessionCoordinator();
        java.time.Clock clock = java.time.Clock.systemUTC();
        VesselLease lease = new VesselLease(persistence.rootAuthorityPort(), authority.serverNodeId(), clock);
        HoldGoods goods = new HoldGoods();
        this.market = new PortMarket(
                persistence.vesselsPort(),
                persistence.voyagesPort(),
                persistence.marketOrdersPort(),
                lease,
                new IslandBankMarket(bank, persistence.islandAuthorityPort(), authority.serverNodeId(), clock),
                goods,
                config.standing(),
                config.ranks(),
                authority.serverNodeId(),
                clock);
        market.usePrices(new com.uxplima.uxmskyblock.core.application.tradewinds.MarketPrices(
                persistence.marketPricesPort(), config.drift(), clock, java.time.Duration.ofSeconds(5)));
        market.useContraband(config.contraband().items(), config.contraband().takers());
        market.useDemand(config.demand());
        this.holds = new CargoHolds(
                service,
                persistence.vesselsPort(),
                new VesselLease(persistence.rootAuthorityPort(), authority.serverNodeId(), java.time.Clock.systemUTC()),
                new CargoTransfer(persistence.cargoJournalPort(), authority.serverNodeId()),
                islands::findIslandAt,
                sessions(coordinator),
                scheduler,
                configuration.messages(),
                com.uxplima.uxmskyblock.bukkit.creative.SealedInventory::holds,
                market::rank);
        Crew crew = new Crew(service, islands::findIslandAt, sessions(coordinator));
        this.harbour = new Harbour(
                market, config, persistence.vesselsPort(), goods, crew, scheduler, configuration.messages(), clock);
        var effectPlayer =
                new com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer(scheduler, configuration.messages());
        harbour.useEffects(effectPlayer, configuration.effectsConfig());
        this.contracts = new ContractDesk(
                new ContractBoard(
                        persistence.contractsPort(),
                        market,
                        persistence.vesselsPort(),
                        goods,
                        lease,
                        authority.serverNodeId(),
                        clock,
                        config.contracts().offered(),
                        config.contracts().atOnce()),
                market,
                config,
                persistence.vesselsPort(),
                goods,
                crew,
                scheduler,
                configuration.messages(),
                clock,
                org.bukkit.Bukkit::getPlayer,
                persistence.islandStoragePort()::findIslandById);
        contracts.useEffects(effectPlayer, configuration.effectsConfig());
        this.sea = new SeaWatch(
                new SeaHazards(
                        persistence.voyageEventsPort(),
                        market,
                        persistence.voyagesPort(),
                        persistence.vesselsPort(),
                        lease,
                        new IslandBankMarket(bank, persistence.islandAuthorityPort(), authority.serverNodeId(), clock),
                        authority.serverNodeId(),
                        clock,
                        new java.util.SplittableRandom(),
                        vessel -> persistence
                                .islandStoragePort()
                                .findIslandById(vessel)
                                .map(com.uxplima.uxmskyblock.core.domain.island.Island::ownerPlayerUuid),
                        config.voyageEvents().chances(),
                        goods,
                        persistence.marketOrdersPort(),
                        config.contraband().atSea()),
                config.voyageEvents(),
                configuration::lootTables,
                com.uxplima.uxmskyblock.bukkit.loot.LootFiller.SERVER,
                scheduler,
                configuration.messages(),
                org.bukkit.Bukkit::getPlayer,
                persistence.islandStoragePort()::findIslandById,
                islands::findIslandAt,
                new java.util.Random());
        sea.useEffects(effectPlayer, configuration.effectsConfig());
        this.boarding = new Boarding(
                new com.uxplima.uxmskyblock.core.application.tradewinds.Piracy(
                        persistence.plunderPort(),
                        market,
                        persistence.vesselsPort(),
                        lease,
                        authority.serverNodeId(),
                        clock,
                        config.piracy().cooldown()),
                config.piracy(),
                service,
                islands::findIslandAt,
                persistence.islandStoragePort()::findIslandIdByProfileId,
                persistence.islandStoragePort()::findIslandById,
                sessions(coordinator),
                org.bukkit.Bukkit::getPlayer,
                uuid -> java.util.Objects.requireNonNullElse(
                        org.bukkit.Bukkit.getOfflinePlayer(uuid).getName(), uuid.toString()),
                scheduler,
                configuration.messages());
        boarding.useEffects(effectPlayer, configuration.effectsConfig());
        harbour.useSea(sea);
        this.listener = new CargoHoldListener(holds);
        this.holdStill = new com.uxplima.uxmskyblock.bukkit.inventory.HoldStillListener(holds::moving);
        start();
        scheduler.async(() -> {
            try {
                int count = service.prime();
                LOGGER.fine(() -> count + " TradeWinds vessels are in memory.");
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, "The TradeWinds vessels could not be read ahead.", e);
            }
        });
    }

    private static CargoHolds.Sessions sessions(
            com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator coordinator) {
        return new CargoHolds.Sessions() {
            @Override
            public com.uxplima.uxmskyblock.bukkit.session.@org.jspecify.annotations.Nullable ActiveSession session(
                    java.util.UUID player) {
                com.uxplima.uxmskyblock.bukkit.session.ActiveSession session = coordinator.getActiveSession(player);
                return session == null || session.isFenced() || !coordinator.inPlay(player) ? null : session;
            }

            @Override
            public void fence(java.util.UUID player, String why) {
                coordinator.selfFencePlayer(com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid.of(player), why);
            }
        };
    }

    public PortMarket market() {
        return market;
    }

    public Harbour harbour() {
        return harbour;
    }

    public Boarding boarding() {
        return boarding;
    }

    public ContractDesk contracts() {
        return contracts;
    }

    public void start() {
        if (!config.enabled() || recovery != null) {
            return;
        }
        recovery = scheduler.repeatAsync(
                () -> {
                    try {
                        int settled = market.recoverAll();
                        if (settled > 0) {
                            LOGGER.info(() -> settled + " TradeWinds market orders were carried on and settled.");
                        }
                    } catch (RuntimeException e) {
                        LOGGER.log(Level.WARNING, "The TradeWinds market orders could not be carried on now.", e);
                    }
                },
                java.time.Duration.ofSeconds(30),
                java.time.Duration.ofMinutes(1));
        watching = scheduler.repeatAsync(
                () -> {
                    try {
                        sea.watch();
                    } catch (RuntimeException e) {
                        LOGGER.log(Level.WARNING, "The TradeWinds seas could not be watched now.", e);
                    }
                },
                java.time.Duration.ofSeconds(5),
                java.time.Duration.ofSeconds(5));
        lateness = scheduler.repeatAsync(
                () -> {
                    try {
                        contracts.failOverdue();
                    } catch (RuntimeException e) {
                        LOGGER.log(Level.WARNING, "The TradeWinds contracts could not be looked over now.", e);
                    }
                },
                java.time.Duration.ofSeconds(15),
                java.time.Duration.ofSeconds(15));
    }

    public void close() {
        for (AutoCloseable running : new AutoCloseable[] {recovery, lateness, watching}) {
            if (running != null) {
                try {
                    running.close();
                } catch (Exception e) {
                    LOGGER.log(Level.FINE, "A TradeWinds task did not stop cleanly.", e);
                }
            }
        }
        recovery = null;
        lateness = null;
        watching = null;
    }

    public CargoHolds holds() {
        return holds;
    }

    public CargoHoldListener listener() {
        return listener;
    }

    public com.uxplima.uxmskyblock.bukkit.inventory.HoldStillListener holdStill() {
        return holdStill;
    }

    public VesselService service() {
        return service;
    }

    public TradeWindsConfiguration config() {
        return config;
    }

    public boolean enabled() {
        return config.enabled();
    }

    public List<CreationActionProvider<IslandStart>> startActions() {
        return config.enabled() ? List.of(new VesselStart(service, scheduler, config.sea())) : List.of();
    }
}
