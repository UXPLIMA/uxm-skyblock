package com.uxplima.uxmskyblock.bukkit.preview;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.persistence.PersistentDataType;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.uxplima.uxmskyblock.bukkit.config.PresetPreview;
import com.uxplima.uxmskyblock.bukkit.i18n.DurationText;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.preset.StarterPreset;
import org.jspecify.annotations.Nullable;

public final class PresetPreviews implements Listener {

    private static final Logger LOGGER = Logger.getLogger(PresetPreviews.class.getName());

    static final NamespacedKey RETURN = Objects.requireNonNull(NamespacedKey.fromString("uxmskyblock:preview_return"));

    static final int ABOVE = 14;

    static final int BACK = 22;

    static final int HURT_KEPT = 256;

    static final Duration RETRY = Duration.ofSeconds(5);

    @FunctionalInterface
    public interface Showroom {
        CompletableFuture<Void> lay(StarterPreset preset, World world, int x, int y, int z);
    }

    private record Look(Location over, UUID token) {}

    private final Supplier<PresetPreview> settings;
    private final Supplier<List<StarterPreset>> presets;
    private final Function<String, @Nullable World> worlds;
    private final Supplier<String> islandWorld;
    private final Supplier<@Nullable Location> spawn;
    private final Showroom showroom;
    private final SchedulerPort scheduler;
    private final Messages messages;
    private final Clock clock;
    private final Map<UUID, Look> looking = new ConcurrentHashMap<>();
    private final Map<UUID, Instant> lastLook = new ConcurrentHashMap<>();
    private final Set<UUID> moving = ConcurrentHashMap.newKeySet();
    private final Map<String, CompletableFuture<Void>> laid = new ConcurrentHashMap<>();
    private final Map<UUID, Instant> hurt = new ConcurrentHashMap<>();

    public PresetPreviews(
            Supplier<PresetPreview> settings,
            Supplier<List<StarterPreset>> presets,
            Function<String, @Nullable World> worlds,
            Supplier<String> islandWorld,
            Supplier<@Nullable Location> spawn,
            Showroom showroom,
            SchedulerPort scheduler,
            Messages messages,
            Clock clock) {
        this.settings = Objects.requireNonNull(settings, "settings must not be null");
        this.presets = Objects.requireNonNull(presets, "presets must not be null");
        this.worlds = Objects.requireNonNull(worlds, "worlds must not be null");
        this.islandWorld = Objects.requireNonNull(islandWorld, "islandWorld must not be null");
        this.spawn = Objects.requireNonNull(spawn, "spawn must not be null");
        this.showroom = Objects.requireNonNull(showroom, "showroom must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public boolean enabled() {
        return settings.get().enabled();
    }

    public boolean looking(Player player) {
        return looking.containsKey(player.getUniqueId());
    }

    public boolean show(Player player, StarterPreset preset) {
        PresetPreview preview = settings.get();
        UUID uuid = player.getUniqueId();
        if (!preview.enabled()) {
            messages.send(player, "preview.off");
            return false;
        }
        if (looking.containsKey(uuid) || player.getGameMode() == GameMode.SPECTATOR) {
            return false;
        }
        Instant now = clock.instant();
        if (!calm(player, preview, now)) {
            messages.send(player, "preview.not_now");
            return false;
        }
        Instant last = lastLook.get(uuid);
        if (last != null) {
            Duration left = Duration.between(now, last.plus(preview.cooldown()));
            if (!left.isNegative() && !left.isZero()) {
                messages.send(
                        player,
                        "preview.cooldown",
                        Placeholder.unparsed("time", DurationText.of(messages, player, left)));
                return false;
            }
        }
        Optional<Location> over = showroomOf(preset, preview);
        if (over.isEmpty()) {
            messages.send(player, "preview.unavailable");
            return false;
        }
        lastLook.put(uuid, now);
        Location middle = over.get();
        World world = Objects.requireNonNull(middle.getWorld());
        var unused = laid.computeIfAbsent(preset.id() + "@" + world.getName(), key -> lay(preset, middle))
                .whenComplete((done, failed) -> scheduler.onEntity(PlayerUuid.of(uuid), () -> {
                    if (failed != null) {
                        laid.remove(preset.id() + "@" + world.getName());
                        LOGGER.log(
                                Level.WARNING, failed, () -> "The showroom of " + preset.id() + " could not be laid");
                        messages.send(player, "preview.unavailable");
                        return;
                    }
                    begin(player, preset, middle, preview);
                }));
        return true;
    }

    private boolean calm(Player player, PresetPreview preview, Instant now) {
        Instant lastHurt = hurt.get(player.getUniqueId());
        return (lastHurt == null || !now.isBefore(lastHurt.plus(preview.calm())))
                && player.getFallDistance() <= 0
                && player.getFireTicks() <= 0
                && !player.isInsideVehicle()
                && !player.isGliding();
    }

    private CompletableFuture<Void> lay(StarterPreset preset, Location middle) {
        CompletableFuture<Void> standing = new CompletableFuture<>();
        World world = Objects.requireNonNull(middle.getWorld());
        scheduler.onRegion(world.getName(), middle.getBlockX() >> 4, middle.getBlockZ() >> 4, () -> {
            try {
                var unused = showroom.lay(preset, world, middle.getBlockX(), middle.getBlockY(), middle.getBlockZ())
                        .whenComplete((done, failed) -> {
                            if (failed != null) {
                                standing.completeExceptionally(failed);
                            } else {
                                standing.complete(null);
                            }
                        });
            } catch (RuntimeException e) {
                standing.completeExceptionally(e);
            }
        });
        return standing;
    }

    Optional<Location> showroomOf(StarterPreset preset, PresetPreview preview) {
        List<String> ids =
                presets.get().stream().map(StarterPreset::id).sorted().toList();
        int index = ids.indexOf(preset.id());
        String named = preview.world().isEmpty() ? islandWorld.get() : preview.world();
        World world = worlds.apply(named);
        if (index < 0 || world == null) {
            return Optional.empty();
        }
        return Optional.of(new Location(world, preview.xOf(index) + 0.5, preview.y(), preview.z() + 0.5));
    }

    private void begin(Player player, StarterPreset preset, Location middle, PresetPreview preview) {
        if (!player.isOnline()
                || looking.containsKey(player.getUniqueId())
                || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (!calm(player, preview, clock.instant())) {
            messages.send(player, "preview.not_now");
            return;
        }
        UUID token = UUID.randomUUID();
        Location over = viewpoint(middle);
        Location stood = player.getLocation();
        if (stood == null) {
            return;
        }
        player.getPersistentDataContainer()
                .set(RETURN, PersistentDataType.STRING, written(stood, player.getGameMode()));
        looking.put(player.getUniqueId(), new Look(over, token));
        player.closeInventory();
        player.setGameMode(GameMode.SPECTATOR);
        moveTo(player, over);
        messages.send(
                player,
                "preview.started",
                Placeholder.unparsed("preset", messages.words(player, preset.displayName())),
                Placeholder.unparsed("time", DurationText.of(messages, player, preview.time())));
        UUID uuid = player.getUniqueId();
        scheduler.asyncAfter(
                preview.time(),
                () -> scheduler.onEntity(PlayerUuid.of(uuid), () -> {
                    Look look = looking.get(uuid);
                    if (look != null && look.token().equals(token) && player.isOnline()) {
                        end(player, true);
                        messages.send(player, "preview.ended");
                    }
                }));
    }

    static Location viewpoint(Location middle) {
        Location over = middle.clone().add(0, ABOVE, -BACK);
        over.setYaw(0f);
        over.setPitch((float) Math.toDegrees(Math.atan2(ABOVE, BACK)));
        return over;
    }

    void end(Player player, boolean back) {
        UUID uuid = player.getUniqueId();
        Optional<Returned> to = returnOf(player);
        if (to.isEmpty()) {
            looking.remove(uuid);
            return;
        }
        Returned returned = to.get();
        if (!back) {
            looking.remove(uuid);
            player.getPersistentDataContainer().remove(RETURN);
            player.setGameMode(returned.mode());
            return;
        }
        land(player, returned.mode(), returned.at() != null ? returned.at() : spawn.get(), true);
    }

    private void land(Player player, GameMode mode, @Nullable Location at, boolean orSpawn) {
        UUID uuid = player.getUniqueId();
        if (at == null) {
            retry(player, orSpawn);
            return;
        }
        moving.add(uuid);
        var unused = player.teleportAsync(at, PlayerTeleportEvent.TeleportCause.PLUGIN)
                .whenComplete((done, failed) -> scheduler.onEntity(PlayerUuid.of(uuid), () -> {
                    moving.remove(uuid);
                    if (failed == null && Boolean.TRUE.equals(done)) {
                        looking.remove(uuid);
                        player.getPersistentDataContainer().remove(RETURN);
                        player.setGameMode(mode);
                    } else {
                        retry(player, orSpawn);
                    }
                }));
    }

    private void retry(Player player, boolean orSpawn) {
        Optional<Returned> to = returnOf(player);
        if (to.isEmpty() || !player.isOnline()) {
            return;
        }
        if (orSpawn) {
            land(player, to.get().mode(), spawn.get(), false);
            return;
        }
        LOGGER.warning(() -> player.getName() + " could not be put back after a look; it is tried again.");
        UUID uuid = player.getUniqueId();
        scheduler.asyncAfter(
                RETRY,
                () -> scheduler.onEntity(PlayerUuid.of(uuid), () -> {
                    if (player.isOnline()) {
                        end(player, true);
                    }
                }));
    }

    private void moveTo(Player player, Location to) {
        UUID uuid = player.getUniqueId();
        moving.add(uuid);
        var unused = player.teleportAsync(to, PlayerTeleportEvent.TeleportCause.PLUGIN)
                .whenComplete((done, failed) -> moving.remove(uuid));
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSpectate(PlayerTeleportEvent event) {
        if (event.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE
                && looking.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (!looking.containsKey(player.getUniqueId()) || moving.contains(player.getUniqueId())) {
            return;
        }
        end(player, false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(org.bukkit.event.entity.EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player) {
            Instant now = clock.instant();
            hurt.put(player.getUniqueId(), now);
            if (hurt.size() > HURT_KEPT) {
                Instant over = now.minus(settings.get().calm());
                hurt.values().removeIf(when -> when.isBefore(over));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Look look = looking.get(event.getPlayer().getUniqueId());
        if (look == null || moving.contains(event.getPlayer().getUniqueId())) {
            return;
        }
        Location to = event.getTo();
        int radius = settings.get().radius();
        Location middle = look.over().clone().add(0, -ABOVE, BACK);
        if (!Objects.equals(to.getWorld(), middle.getWorld())
                || horizontal(to, middle) > (double) radius * radius
                || Math.abs(to.getY() - middle.getY()) > radius) {
            moveTo(event.getPlayer(), look.over());
        }
    }

    private static double horizontal(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        moving.remove(uuid);
        if (looking.remove(uuid) != null) {
            returnOf(player).ifPresent(returned -> player.setGameMode(returned.mode()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Optional<Returned> left = returnOf(player);
        if (left.isEmpty()) {
            return;
        }
        Location here = player.getLocation();
        if (here != null) {
            looking.put(
                    player.getUniqueId(), new Look(viewpoint(here.clone().add(0, -ABOVE, BACK)), UUID.randomUUID()));
        }
        player.setGameMode(GameMode.SPECTATOR);
        scheduler.onEntity(PlayerUuid.of(player.getUniqueId()), () -> {
            if (player.isOnline()) {
                end(player, true);
            }
        });
    }

    record Returned(@Nullable Location at, GameMode mode) {}

    private Optional<Returned> returnOf(Player player) {
        String written = player.getPersistentDataContainer().get(RETURN, PersistentDataType.STRING);
        return written == null ? Optional.empty() : read(written, worlds);
    }

    static String written(Location at, GameMode mode) {
        World world = Objects.requireNonNull(at.getWorld(), "a place to return to is in a world");
        return String.join(
                ";",
                world.getName(),
                Double.toString(at.getX()),
                Double.toString(at.getY()),
                Double.toString(at.getZ()),
                Float.toString(at.getYaw()),
                Float.toString(at.getPitch()),
                mode.name());
    }

    static Optional<Returned> read(String written, Function<String, @Nullable World> worlds) {
        String[] parts = written.split(";", -1);
        if (parts.length != 7) {
            return Optional.of(new Returned(null, GameMode.SURVIVAL));
        }
        GameMode mode;
        try {
            mode = GameMode.valueOf(parts[6].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unreadable) {
            mode = GameMode.SURVIVAL;
        }
        World world = worlds.apply(parts[0]);
        try {
            return Optional.of(new Returned(
                    world == null
                            ? null
                            : new Location(
                                    world,
                                    Double.parseDouble(parts[1]),
                                    Double.parseDouble(parts[2]),
                                    Double.parseDouble(parts[3]),
                                    Float.parseFloat(parts[4]),
                                    Float.parseFloat(parts[5])),
                    mode));
        } catch (NumberFormatException unreadable) {
            return Optional.of(new Returned(null, mode));
        }
    }
}
