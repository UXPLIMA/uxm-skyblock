package com.uxplima.uxmskyblock.bukkit.state;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.bukkit.config.CarriedStateConfiguration;
import com.uxplima.uxmskyblock.bukkit.creative.InventoryCodec;
import com.uxplima.uxmskyblock.bukkit.creative.SealedInventory;
import com.uxplima.uxmskyblock.bukkit.inventory.BukkitInventorySerializer;
import com.uxplima.uxmskyblock.bukkit.session.ActiveSession;
import com.uxplima.uxmskyblock.core.application.inventory.CarriedStatePort;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.inventory.ProfileInventoryRecord;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import org.jspecify.annotations.Nullable;

public final class PlayerStates {

    private static final Logger LOGGER = Logger.getLogger(PlayerStates.class.getName());
    private static final Set<UUID> SWAPPING = ConcurrentHashMap.newKeySet();

    public interface Advancements {
        Set<String> earned(Player player);

        void earn(Player player, Set<String> criteria);
    }

    public interface Worlds {
        List<String> presetWorlds();

        String islandWorld();

        Optional<String> homeOf(org.bukkit.Location place);
    }

    public interface Sessions {
        @Nullable ActiveSession session(UUID player);

        boolean inPlay(UUID player);

        ServerNodeId node();
    }

    private final Supplier<CarriedStateConfiguration> config;
    private final Worlds worlds;
    private final InventoryCodec codec;
    private final Advancements advancements;
    private final CarriedStatePort store;
    private final Sessions sessions;
    private final SchedulerPort scheduler;
    private final Map<UUID, String> carried = new ConcurrentHashMap<>();
    private final Set<UUID> reading = ConcurrentHashMap.newKeySet();

    public PlayerStates(
            Supplier<CarriedStateConfiguration> config,
            Worlds worlds,
            InventoryCodec codec,
            Advancements advancements,
            CarriedStatePort store,
            Sessions sessions,
            SchedulerPort scheduler) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.worlds = Objects.requireNonNull(worlds, "worlds must not be null");
        this.codec = Objects.requireNonNull(codec, "codec must not be null");
        this.advancements = Objects.requireNonNull(advancements, "advancements must not be null");
        this.store = Objects.requireNonNull(store, "store must not be null");
        this.sessions = Objects.requireNonNull(sessions, "sessions must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
    }

    public static boolean isSwapping(Player player) {
        return SWAPPING.contains(player.getUniqueId());
    }

    public Optional<String> carried(Player player) {
        return Optional.ofNullable(carried.get(player.getUniqueId()));
    }

    public void sessionActive(Player player) {
        ActiveSession session = sessions.session(player.getUniqueId());
        if (!config.get().enabled() || session == null) {
            return;
        }
        carried.remove(player.getUniqueId());
        read(player, session);
    }

    private void read(Player player, ActiveSession session) {
        UUID uuid = player.getUniqueId();
        if (!reading.add(uuid)) {
            return;
        }
        ProfileId profile = session.activeProfileId();
        String here = groupHere(player, config.get());
        scheduler.async(() -> {
            Optional<String> group;
            try {
                group = Optional.of(store.carriedGroup(profile).orElseGet(() -> store.carryFirst(profile, here)));
            } catch (RuntimeException e) {
                reading.remove(uuid);
                LOGGER.log(Level.WARNING, e, () -> "The group " + profile + " carries for could not be read");
                return;
            }
            scheduler.onEntity(PlayerUuid.of(uuid), () -> {
                reading.remove(uuid);
                if (group.isPresent()
                        && player.isOnline()
                        && session.activeProfileId().equals(profile)
                        && !session.isFenced()) {
                    carried.put(uuid, group.get());
                    arrived(player);
                }
            });
        });
    }

    public void left(Player player) {
        carried.remove(player.getUniqueId());
        reading.remove(player.getUniqueId());
    }

    public boolean arrived(Player player) {
        CarriedStateConfiguration settings = config.get();
        if (!settings.enabled()) {
            return false;
        }
        String to = groupHere(player, settings);
        UUID uuid = player.getUniqueId();
        ActiveSession session = sessions.session(uuid);
        String from = carried.get(uuid);
        if (from == null) {
            if (session != null && !session.isFenced()) {
                read(player, session);
            }
            return false;
        }
        if (from.equals(to) || session == null || session.isFenced() || !sessions.inPlay(uuid)) {
            return false;
        }
        player.closeInventory();
        if (session.selfWriteOutstanding()) {
            return false;
        }
        SWAPPING.add(uuid);
        cross(player, session, from, to, settings);
        return true;
    }

    private void cross(
            Player player, ActiveSession session, String from, String to, CarriedStateConfiguration settings) {
        UUID uuid = player.getUniqueId();
        SealedInventory.lift(player, codec);
        session.leavePlay();
        ProfileInventoryRecord leaving = BukkitInventorySerializer.snapshotPlayer(
                player, session.activeProfileId(), session.lastDurableVersion());
        CarriedStatePort.Crossing crossing = new CarriedStatePort.Crossing(
                PlayerUuid.of(uuid),
                session.activeProfileId(),
                sessions.node(),
                session.sessionEpoch(),
                from,
                to,
                leaving,
                List.copyOf(advancements.earned(player)),
                settings.keeps().parts());
        scheduler.async(() -> {
            CarriedStatePort.Crossed crossed;
            session.writes().lock();
            try {
                crossed = store.cross(crossing);
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, e, () -> player.getName() + " could not cross from " + from + " to " + to);
                crossed = new CarriedStatePort.Crossed.Refused(String.valueOf(e.getMessage()));
            } finally {
                session.writes().unlock();
            }
            CarriedStatePort.Crossed landed = crossed;
            scheduler.onEntity(PlayerUuid.of(uuid), () -> land(player, session, crossing, landed));
        });
    }

    private void land(
            Player player,
            ActiveSession session,
            CarriedStatePort.Crossing crossing,
            CarriedStatePort.Crossed crossed) {
        UUID uuid = player.getUniqueId();
        try {
            if (crossed instanceof CarriedStatePort.Crossed.Done done) {
                if (!player.isOnline() || session.isFenced()) {
                    return;
                }
                advancements.earn(player, Set.copyOf(done.advancements()));
                BukkitInventorySerializer.applyToPlayer(player, done.carried());
                SealedInventory.forget(player);
                session.setLastDurableVersion(done.carried().version());
                carried.put(uuid, crossing.to());
            } else if (crossed instanceof CarriedStatePort.Crossed.Refused refused) {
                LOGGER.fine(() -> player.getName() + " stays with " + crossing.from() + ": " + refused.why());
            }
        } finally {
            session.enterPlay();
            SWAPPING.remove(uuid);
        }
    }

    public boolean pending(Player player) {
        CarriedStateConfiguration settings = config.get();
        if (!settings.enabled()) {
            return false;
        }
        if (SWAPPING.contains(player.getUniqueId())) {
            return true;
        }
        String from = carried.get(player.getUniqueId());
        return from == null || !groupHere(player, settings).equals(from);
    }

    private String groupHere(Player player, CarriedStateConfiguration settings) {
        List<String> presets = worlds.presetWorlds();
        Optional<String> named = settings.groupOf(player.getWorld().getName(), presets);
        if (named.isPresent()) {
            return named.get();
        }
        org.bukkit.Location place = player.getLocation();
        Optional<String> island = place == null
                ? Optional.empty()
                : worlds.homeOf(place).flatMap(home -> settings.groupOf(home, presets));
        if (island.isPresent()) {
            return island.get();
        }
        String own = worlds.islandWorld();
        return settings.groupOf(own, presets).orElse(own);
    }
}
