package com.uxplima.uxmskyblock.bukkit.module.builtin;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import com.uxplima.uxmskyblock.bukkit.config.BankConfiguration;
import com.uxplima.uxmskyblock.core.application.bank.IslandBankruptcyService;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.application.module.AbstractFeatureModule;
import com.uxplima.uxmskyblock.core.application.module.ModuleContext;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.bank.BankruptcyCycleResult;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.module.ModuleDescriptor;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import org.jspecify.annotations.Nullable;

public final class BankUpkeepFeatureModule extends AbstractFeatureModule {

    private final IslandBankruptcyService bankruptcyService;
    private final BankConfiguration configuration;
    private final SchedulerPort scheduler;
    private final Supplier<List<Island>> islandsSupplier;
    private final ServerNodeId serverNodeId;
    private @Nullable AutoCloseable upkeepTask;

    private static final Duration POLL = Duration.ofMinutes(1);

    private volatile long settledPeriod = Long.MIN_VALUE;

    private volatile long pendingPeriod = Long.MIN_VALUE;

    private volatile List<Island> pending = List.of();

    private final AtomicBoolean running = new AtomicBoolean();

    public BankUpkeepFeatureModule(
            IslandBankruptcyService bankruptcyService,
            BankConfiguration configuration,
            SchedulerPort scheduler,
            Supplier<List<Island>> islandsSupplier,
            ServerNodeId serverNodeId) {
        super(new ModuleDescriptor(
                "bank-upkeep",
                "1.0.0",
                List.of("core >= 1.0.0"),
                List.of(),
                List.of("island-bank-upkeep", "bankruptcy-protection"),
                ">=1.0.0",
                false));
        this.bankruptcyService = Objects.requireNonNull(bankruptcyService, "bankruptcyService must not be null");
        this.configuration = Objects.requireNonNull(configuration, "configuration must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.islandsSupplier = Objects.requireNonNull(islandsSupplier, "islandsSupplier must not be null");
        this.serverNodeId = Objects.requireNonNull(serverNodeId, "serverNodeId must not be null");
    }

    public BankUpkeepFeatureModule(
            IslandBankruptcyService bankruptcyService,
            BankConfiguration configuration,
            SchedulerPort scheduler,
            IslandStoragePort islandStoragePort,
            java.util.List<String> worlds,
            ServerNodeId serverNodeId) {
        this(
                bankruptcyService,
                configuration,
                scheduler,
                () -> worlds.stream()
                        .flatMap(world ->
                                Objects.requireNonNull(islandStoragePort, "islandStoragePort")
                                        .findAllByWorld(world)
                                        .stream())
                        .toList(),
                serverNodeId);
    }

    @Override
    protected void onEnable(ModuleContext context) {
        context.registerService(IslandBankruptcyService.class, bankruptcyService);
        context.registerService(BankConfiguration.class, configuration);

        if (configuration.upkeepPolicy().enabled()) {
            Duration interval = configuration.upkeepPolicy().interval();
            Duration poll = interval.compareTo(POLL) < 0 ? interval : POLL;
            this.upkeepTask = scheduler.repeatAsync(() -> runUpkeepCycle(Instant.now()), Duration.ofSeconds(60), poll);
        }
    }

    @Override
    protected void onDisable() {
        if (upkeepTask != null) {
            try {
                upkeepTask.close();
            } catch (Exception expected) {
                // ignored
            }
            upkeepTask = null;
        }
    }

    public void runUpkeepCycle(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        if (!configuration.upkeepPolicy().enabled()) {
            return;
        }
        long period = configuration.upkeepPolicy().periodOf(now);
        if (period == settledPeriod || !running.compareAndSet(false, true)) {
            return;
        }
        try {
            List<Island> islands = period == pendingPeriod ? pending : islandsSupplier.get();
            List<Island> retry = new ArrayList<>();
            for (Island island : islands) {
                try {
                    BankruptcyCycleResult result = bankruptcyService.processUpkeepCycle(
                            island.id(), island.members().size(), now, serverNodeId);
                    if (result instanceof BankruptcyCycleResult.Deferred) {
                        retry.add(island);
                    }
                } catch (Exception ignored) {
                    retry.add(island);
                }
            }
            if (retry.isEmpty()) {
                settledPeriod = period;
            } else {
                pending = List.copyOf(retry);
                pendingPeriod = period;
            }
        } finally {
            running.set(false);
        }
    }

    public IslandBankruptcyService bankruptcyService() {
        return bankruptcyService;
    }

    public BankConfiguration configuration() {
        return configuration;
    }
}
