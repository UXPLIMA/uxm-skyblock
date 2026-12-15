package com.uxplima.uxmskyblock.bukkit.fly;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ToIntBiFunction;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;

import com.uxplima.uxmskyblock.bukkit.arrival.Arrival;
import com.uxplima.uxmskyblock.bukkit.arrival.ArrivalObserver;
import com.uxplima.uxmskyblock.bukkit.config.IslandFlyConfiguration;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandPermission;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;

public final class IslandFly implements Listener, ArrivalObserver {

    static final NamespacedKey MARK = new NamespacedKey("uxmskyblock", "island-fly");

    private static final String UNREAD = "fly.reading";

    static final Duration UNREAD_FOR = Duration.ofSeconds(10);

    static final Duration SPARED_FOR = Duration.ofSeconds(30);

    private final IslandFlyConfiguration config;
    private final Function<Location, Optional<Island>> islandAt;
    private final Function<UUID, Optional<ProfileId>> activeProfile;
    private final ToIntBiFunction<IslandId, UpgradeId> tierOf;
    private final Messages messages;
    private final BiConsumer<String, Player> effects;
    private final Clock clock;

    private final Set<UUID> flying = ConcurrentHashMap.newKeySet();

    private final Map<UUID, Instant> spared = new ConcurrentHashMap<>();

    private final Map<UUID, Instant> unreadSince = new ConcurrentHashMap<>();

    public IslandFly(
            IslandFlyConfiguration config,
            Function<Location, Optional<Island>> islandAt,
            Function<UUID, Optional<ProfileId>> activeProfile,
            ToIntBiFunction<IslandId, UpgradeId> tierOf,
            Messages messages,
            BiConsumer<String, Player> effects,
            Clock clock) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.islandAt = Objects.requireNonNull(islandAt, "islandAt must not be null");
        this.activeProfile = Objects.requireNonNull(activeProfile, "activeProfile must not be null");
        this.tierOf = Objects.requireNonNull(tierOf, "tierOf must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.effects = Objects.requireNonNull(effects, "effects must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public boolean flies(Player player) {
        return flying.contains(player.getUniqueId());
    }

    public void toggle(Player player) {
        Objects.requireNonNull(player, "player must not be null");
        if (flying.remove(player.getUniqueId())) {
            ground(player);
            messages.send(player, "fly.off");
            fireMilestone("island-fly-off", player);
            return;
        }
        Location here = player.getLocation();
        Optional<String> refused = here == null ? Optional.of("fly.not_here") : refusal(player, here);
        if (refused.isPresent()) {
            messages.send(player, refused.get());
            return;
        }
        if (player.getAllowFlight()) {
            messages.send(player, "fly.already");
            return;
        }
        flying.add(player.getUniqueId());
        player.getPersistentDataContainer().set(MARK, PersistentDataType.BYTE, (byte) 1);
        player.setAllowFlight(true);
        player.setFlying(true);
        messages.send(player, "fly.on");
        fireMilestone("island-fly-on", player);
    }

    Optional<String> refusal(Player player, Location at) {
        if (!config.enabled()) {
            return Optional.of("fly.disabled");
        }
        if (!config.permission().isEmpty() && !player.hasPermission(config.permission())) {
            return Optional.of("fly.no_permission");
        }
        Optional<Island> island = islandAt.apply(at);
        Optional<ProfileId> profile = activeProfile.apply(player.getUniqueId());
        if (island.isEmpty()
                || profile.isEmpty()
                || (!island.get().isMember(profile.get()) && !island.get().isOwner(profile.get()))) {
            return Optional.of("fly.not_here");
        }
        if (!island.get().isOwner(profile.get())
                && !island.get().hasPermission(profile.get(), IslandPermission.ISLAND_FLY)) {
            return Optional.of("fly.role");
        }
        UpgradeId upgrade = config.requiredUpgrade();
        if (upgrade != null) {
            int tier = tierOf.applyAsInt(island.get().id(), upgrade);
            if (tier < 0) {
                return Optional.of(UNREAD);
            }
            if (tier < 1) {
                return Optional.of("fly.upgrade");
            }
        }
        return Optional.empty();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!flying.contains(player.getUniqueId()) || !event.hasChangedBlock()) {
            return;
        }
        check(player, event.getTo());
    }

    @Override
    public void arrived(Arrival arrival) {
        if (flying.contains(arrival.player().getUniqueId())) {
            check(arrival.player(), arrival.to());
        }
    }

    private void check(Player player, Location at) {
        Optional<String> refused = refusal(player, at);
        if (refused.isEmpty()) {
            unreadSince.remove(player.getUniqueId());
            return;
        }
        if (refused.get().equals(UNREAD)) {
            Instant since = unreadSince.computeIfAbsent(player.getUniqueId(), uuid -> clock.instant());
            if (!clock.instant().isAfter(since.plus(UNREAD_FOR))) {
                return;
            }
        }
        unreadSince.remove(player.getUniqueId());
        if (!flying.remove(player.getUniqueId())) {
            return;
        }
        ground(player);
        if (config.spareFall()) {
            spared.put(player.getUniqueId(), clock.instant());
        }
        messages.send(player, "fly.lost");
        fireMilestone("island-fly-lost", player);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL || !(event.getEntity() instanceof Player player)) {
            return;
        }
        Instant at = spared.remove(player.getUniqueId());
        if (at != null && !clock.instant().isAfter(at.plus(SPARED_FOR))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!flying.contains(player.getUniqueId())
                && player.getPersistentDataContainer().has(MARK)) {
            ground(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        spared.remove(player.getUniqueId());
        unreadSince.remove(player.getUniqueId());
        if (flying.remove(player.getUniqueId())) {
            ground(player);
        }
    }

    private static void ground(Player player) {
        player.getPersistentDataContainer().remove(MARK);
        GameMode mode = player.getGameMode();
        if (mode == GameMode.CREATIVE || mode == GameMode.SPECTATOR) {
            return;
        }
        player.setFlying(false);
        player.setAllowFlight(false);
    }

    private void fireMilestone(String interaction, Player player) {
        effects.accept(interaction, player);
    }
}
