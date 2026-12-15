package com.uxplima.uxmskyblock.bukkit.stranger;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Logger;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.potion.PotionEffect;

import com.uxplima.uxmskyblock.bukkit.config.StrangerRealmsConfiguration;
import com.uxplima.uxmskyblock.bukkit.effect.PotionEffectLines;
import com.uxplima.uxmskyblock.core.domain.stranger.DistressPalette;

public final class UpsideDownSpawns implements Listener {

    private static final Logger LOGGER = Logger.getLogger(UpsideDownSpawns.class.getName());

    public static final String NONE = "NONE";

    @FunctionalInterface
    public interface Births {

        Entity bear(Location at, EntityType type);
    }

    private final Realms realms;
    private final Set<CreatureSpawnEvent.SpawnReason> reasons = new HashSet<>();
    private final DistressPalette turn;
    private final List<PotionEffect> effects;
    private final Births births;
    private final java.util.Map<String, Optional<EntityType>> creatures =
            new java.util.concurrent.ConcurrentHashMap<>();

    public UpsideDownSpawns(Realms realms, StrangerRealmsConfiguration.Mobs mobs, Births births) {
        this.realms = Objects.requireNonNull(realms, "realms must not be null");
        this.births = Objects.requireNonNull(births, "births must not be null");
        for (String reason : mobs.reasons()) {
            try {
                reasons.add(CreatureSpawnEvent.SpawnReason.valueOf(reason.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                LOGGER.warning(
                        () -> "modules/strangerrealms.conf mobs reasons: the server has no reason " + reason + ".");
            }
        }
        List<String> unread = new ArrayList<>();
        this.turn = DistressPalette.parse(mobs.turn(), unread);
        for (String line : unread) {
            LOGGER.warning(() -> "modules/strangerrealms.conf mobs turn: " + line + " is not FROM:TO.");
        }
        this.effects = PotionEffectLines.allWritten("modules/strangerrealms.conf mobs effects", mobs.effects());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBirth(CreatureSpawnEvent event) {
        if (!reasons.contains(event.getSpawnReason())) {
            return;
        }
        Location at = event.getLocation();
        if (at.getWorld() == null
                || !realms.placeOf(at.getWorld().getName(), at.getBlockX(), at.getBlockZ())
                        .map(Realms.Place::upsideDown)
                        .orElse(false)) {
            return;
        }
        String name = event.getEntityType().name();
        String into = turn.distressed(name);
        if (into.equals(name)) {
            corrupt(event.getEntity());
            return;
        }
        if (NONE.equals(into)) {
            event.setCancelled(true);
            return;
        }
        EntityType type =
                creatures.computeIfAbsent(into, UpsideDownSpawns::creatureNamed).orElse(null);
        if (type == null) {
            corrupt(event.getEntity());
            return;
        }
        event.setCancelled(true);
        if (births.bear(at, type) instanceof LivingEntity born) {
            corrupt(born);
        }
    }

    private void corrupt(LivingEntity creature) {
        for (PotionEffect effect : effects) {
            creature.addPotionEffect(effect);
        }
    }

    private static Optional<EntityType> creatureNamed(String name) {
        try {
            EntityType type = EntityType.valueOf(name);
            if (type.isSpawnable() && type.isAlive()) {
                return Optional.of(type);
            }
        } catch (IllegalArgumentException e) {
            // ignored
        }
        LOGGER.warning(() -> "modules/strangerrealms.conf mobs turn names " + name + ", which is no creature.");
        return Optional.empty();
    }
}
