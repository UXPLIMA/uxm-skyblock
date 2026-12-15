package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.util.Objects;

import com.uxplima.uxmskyblock.bukkit.listener.IslandProtectionListener;
import com.uxplima.uxmskyblock.core.application.lifecycle.LifecycleService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.persistence.bootstrap.PersistenceBootstrap;
import org.jspecify.annotations.Nullable;

final class PlayerRulesWiring {

    private final com.uxplima.uxmskyblock.bukkit.lifecycle.PlayerLifecycle playerLifecycle;
    private final com.uxplima.uxmskyblock.bukkit.arrival.ArrivalWatch arrivalWatch;
    private final com.uxplima.uxmskyblock.bukkit.fly.IslandFly islandFly;
    private final com.uxplima.uxmskyblock.bukkit.islandeffect.IslandEffects islandEffects;
    private final com.uxplima.uxmskyblock.bukkit.upgrade.IslandRates islandRates;
    private @Nullable AutoCloseable effectRounds;
    private @Nullable AutoCloseable arrivalRounds;

    PlayerRulesWiring(
            ConfigurationWiring config,
            PersistenceBootstrap persistence,
            AuthorityWiring authority,
            SchedulerPort scheduler,
            IslandProtectionListener protectionListener,
            EconomicWiring economic,
            GameplayCreationWiring creation) {
        Objects.requireNonNull(config, "config must not be null");
        this.playerLifecycle = new com.uxplima.uxmskyblock.bukkit.lifecycle.PlayerLifecycle(
                new LifecycleService(
                        config.lifecycleConfig().policy(),
                        persistence.lifecycleOwedEffectsPort(),
                        creation.gameModeHierarchyService()::modeOf,
                        creation.gameModeHierarchyService()::knownModeOf,
                        authority.profileTypes()::of,
                        authority.profileTypes()::known),
                scheduler,
                authority.sessionCoordinator()::activeProfile);
        authority.sessionCoordinator().whenSessionActive(this.playerLifecycle::onSessionActive);
        this.arrivalWatch = new com.uxplima.uxmskyblock.bukkit.arrival.ArrivalWatch(
                scheduler,
                () -> org.bukkit.Bukkit.getWorlds().getFirst().getSpawnLocation(),
                java.time.Clock.systemUTC());
        com.uxplima.uxmskyblock.bukkit.upgrade.CachedTiers cachedTiers =
                new com.uxplima.uxmskyblock.bukkit.upgrade.CachedTiers(economic.upgradeService());
        com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer flyEffects =
                new com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer(scheduler, config.messages());
        this.islandFly = new com.uxplima.uxmskyblock.bukkit.fly.IslandFly(
                config.flyConfig(),
                protectionListener::findIslandAt,
                authority.sessionCoordinator()::activeProfile,
                cachedTiers::bought,
                config.messages(),
                (interaction, player) -> flyEffects.fire(config.effectsConfig(), interaction, player),
                java.time.Clock.systemUTC());

        com.uxplima.uxmskyblock.bukkit.booster.IslandBoosterListener boosters = economic.boosterListener();
        this.islandRates = new com.uxplima.uxmskyblock.bukkit.upgrade.IslandRates(
                protectionListener::findIslandAt,
                cachedTiers::bought,
                economic.upgradeService()::definitions,
                boosters == null ? (island, kind) -> 1.0 : boosters::cachedMultiplier,
                scheduler,
                () -> java.util.concurrent.ThreadLocalRandom.current().nextDouble());
        boolean missionBoosters = config.moduleSettings().isModuleEnabled("boosters");
        com.uxplima.uxmskyblock.core.application.booster.IslandBoosterService missionBoost = economic.boosterService();
        creation.missionService()
                .useRewards(new com.uxplima.uxmskyblock.bukkit.mission.MissionPayout(
                        economic.bankService(),
                        persistence.islandStoragePort(),
                        config.nodeConfig().nodeId(),
                        island -> missionBoosters
                                ? missionBoost.getEffectiveMultiplier(
                                        island,
                                        com.uxplima.uxmskyblock.core.domain.booster.BoosterCategory.MISSION_REWARDS,
                                        java.time.Instant.now())
                                : 1.0,
                        scheduler,
                        player -> java.util.Optional.ofNullable(org.bukkit.Bukkit.getOfflinePlayer(player.value())
                                .getName()),
                        line -> scheduler.onGlobal(
                                () -> org.bukkit.Bukkit.dispatchCommand(org.bukkit.Bukkit.getConsoleSender(), line))));

        this.islandEffects = new com.uxplima.uxmskyblock.bukkit.islandeffect.IslandEffects(
                config.islandEffectsConfig(),
                protectionListener::findIslandAt,
                authority.sessionCoordinator()::activeProfile,
                economic.upgradeService()::definitions,
                cachedTiers::bought,
                scheduler,
                org.bukkit.Bukkit::getOnlinePlayers);
    }

    public com.uxplima.uxmskyblock.bukkit.upgrade.IslandRates islandRates() {
        return islandRates;
    }

    public com.uxplima.uxmskyblock.bukkit.fly.IslandFly islandFly() {
        return islandFly;
    }

    public com.uxplima.uxmskyblock.bukkit.arrival.ArrivalWatch arrivalWatch() {
        return arrivalWatch;
    }

    public void startArrivals() {
        if (arrivalRounds == null) {
            arrivalRounds = arrivalWatch.start();
        }
        if (effectRounds == null) {
            effectRounds = islandEffects.start();
        }
    }

    public void stopArrivals() {
        AutoCloseable effects = effectRounds;
        effectRounds = null;
        if (effects != null) {
            try {
                effects.close();
            } catch (Exception e) {
                java.util.logging.Logger.getLogger(PlayerRulesWiring.class.getName())
                        .log(java.util.logging.Level.WARNING, "The island effects did not stop cleanly", e);
            }
        }
        AutoCloseable rounds = arrivalRounds;
        arrivalRounds = null;
        if (rounds != null) {
            try {
                rounds.close();
            } catch (Exception e) {
                java.util.logging.Logger.getLogger(PlayerRulesWiring.class.getName())
                        .log(java.util.logging.Level.WARNING, "The arrival watch did not stop cleanly", e);
            }
        }
    }

    public com.uxplima.uxmskyblock.bukkit.lifecycle.PlayerLifecycle playerLifecycle() {
        return playerLifecycle;
    }
}
