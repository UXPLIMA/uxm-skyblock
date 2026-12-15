package com.uxplima.uxmskyblock.bukkit.ward;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Tameable;
import org.bukkit.event.Listener;
import org.bukkit.util.Vector;

import com.uxplima.uxmskyblock.bukkit.arrival.Arrival;
import com.uxplima.uxmskyblock.bukkit.arrival.ArrivalCause;
import com.uxplima.uxmskyblock.bukkit.arrival.ArrivalObserver;
import com.uxplima.uxmskyblock.bukkit.config.ProtectionConfiguration;
import com.uxplima.uxmskyblock.core.application.ward.KineticWardService;
import com.uxplima.uxmskyblock.core.application.ward.KineticWardService.TargetEntity;
import com.uxplima.uxmskyblock.core.domain.ward.KineticRepulsionResult;
import com.uxplima.uxmskyblock.core.domain.ward.KineticRepulsionResult.RepulsedEntity;

public final class KineticWardListener implements Listener, ArrivalObserver {

    private final ProtectionConfiguration config;
    private final KineticWardService wardService;

    private volatile com.uxplima.uxmskyblock.bukkit.effect.@org.jspecify.annotations.Nullable InteractionEffects
            effects;

    private volatile com.uxplima.uxmskyblock.bukkit.effect.@org.jspecify.annotations.Nullable InteractionEffectPlayer
            effectPlayer;

    public void useEffects(
            com.uxplima.uxmskyblock.bukkit.effect.@org.jspecify.annotations.Nullable InteractionEffects effects,
            com.uxplima.uxmskyblock.bukkit.effect.@org.jspecify.annotations.Nullable InteractionEffectPlayer player) {
        this.effects = effects;
        this.effectPlayer = player;
    }

    public KineticWardListener(ProtectionConfiguration config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.wardService = new KineticWardService(
                config.kineticWardRadius(), config.kineticWardForce(), config.kineticWardVerticalLift());
    }

    public KineticWardListener(ProtectionConfiguration config, KineticWardService wardService) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.wardService = Objects.requireNonNull(wardService, "wardService must not be null");
    }

    @Override
    public void arrived(Arrival arrival) {
        if (!config.kineticWardEnabled()
                || (arrival.cause() != ArrivalCause.TELEPORT && arrival.cause() != ArrivalCause.PEARL)) {
            return;
        }
        Location dest = arrival.to();
        if (dest.getWorld() == null) {
            return;
        }
        triggerKineticWave(dest, arrival.player());
    }

    public void triggerKineticWave(Location center) {
        triggerKineticWave(center, null);
    }

    public void triggerKineticWave(Location center, org.bukkit.entity.@org.jspecify.annotations.Nullable Player who) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }

        double radius = config.kineticWardRadius();
        List<Entity> nearbyEntities = new ArrayList<>(world.getNearbyEntities(center, radius, radius, radius));

        List<TargetEntity> targets = new ArrayList<>();
        List<Entity> matchedBukkitEntities = new ArrayList<>();

        for (Entity e : nearbyEntities) {
            if (e instanceof Monster) {
                if (e instanceof Tameable tameable && tameable.isTamed()) {
                    continue;
                }
                targets.add(new TargetEntity(
                        e.getUniqueId().toString(),
                        e.getLocation().getX(),
                        e.getLocation().getY(),
                        e.getLocation().getZ()));
                matchedBukkitEntities.add(e);
            }
        }

        if (targets.isEmpty()) {
            return;
        }

        KineticRepulsionResult result =
                wardService.calculateRepulsion(center.getX(), center.getY(), center.getZ(), targets);

        for (int i = 0; i < result.repulsedEntities().size(); i++) {
            RepulsedEntity rep = result.repulsedEntities().get(i);
            Entity bukkitEntity = matchedBukkitEntities.get(i);
            bukkitEntity.setVelocity(new Vector(rep.velocityX(), rep.velocityY(), rep.velocityZ()));
        }

        com.uxplima.uxmskyblock.bukkit.effect.InteractionEffects written = this.effects;
        com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer plays = this.effectPlayer;
        if (written != null && plays != null && who != null) {
            plays.fire(written, "kinetic-ward", who);
        }
    }

    public KineticWardService wardService() {
        return wardService;
    }
}
