package com.uxplima.uxmskyblock.bukkit.chunkblock;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.listener.IslandProtectionListener;
import com.uxplima.uxmskyblock.core.application.chunkblock.ChunkBlockService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkPos;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkTerritory;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkTiers;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;

public final class ChunkSigns implements Listener {

    public record Spot(double x, double y, double z) {}

    record Place(String world, IslandBounds bounds, double y) {}

    private final ChunkBlockService service;
    private final ChunkTiers tiers;
    private final IslandProtectionListener islands;

    private volatile java.util.function.Predicate<String> worlds = world -> true;

    private final SchedulerPort scheduler;
    private final SignPainter painter;
    private final Messages messages;
    private final Function<IslandId, Optional<IslandLocation>> locationOf;
    private final Function<UUID, Optional<ProfileId>> activeProfile;
    private final BiConsumer<Player, ChunkPos> open;
    private final Map<IslandId, Place> places = new ConcurrentHashMap<>();

    public ChunkSigns(
            ChunkBlockService service,
            ChunkTiers tiers,
            IslandProtectionListener islands,
            SchedulerPort scheduler,
            SignPainter painter,
            Messages messages,
            Function<IslandId, Optional<IslandLocation>> locationOf,
            Function<UUID, Optional<ProfileId>> activeProfile,
            BiConsumer<Player, ChunkPos> open) {
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.tiers = Objects.requireNonNull(tiers, "tiers must not be null");
        this.islands = Objects.requireNonNull(islands, "islands must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.painter = Objects.requireNonNull(painter, "painter must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.locationOf = Objects.requireNonNull(locationOf, "locationOf must not be null");
        this.activeProfile = Objects.requireNonNull(activeProfile, "activeProfile must not be null");
        this.open = Objects.requireNonNull(open, "open must not be null");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        loaded(event.getWorld(), event.getChunk().getX(), event.getChunk().getZ());
    }

    public void drawLoaded(java.util.Collection<World> loadedWorlds) {
        for (World world : loadedWorlds) {
            for (org.bukkit.Chunk chunk : world.getLoadedChunks()) {
                loaded(world, chunk.getX(), chunk.getZ());
            }
        }
    }

    private void loaded(World world, int chunkX, int chunkZ) {
        Optional<Island> island = islandAt(new Location(world, (chunkX << 4) + 8, 0, (chunkZ << 4) + 8));
        if (island.isEmpty() || service.inMemory(island.get().id()).isEmpty()) {
            return;
        }
        IslandId islandId = island.get().id();
        ChunkPos chunk = new ChunkPos(chunkX, chunkZ);
        Place place = places.get(islandId);
        if (place != null) {
            scheduler.onRegion(world.getName(), chunkX, chunkZ, () -> redraw(islandId, place, chunk));
            return;
        }
        scheduler.async(() -> placeOf(islandId)
                .ifPresent(
                        read -> scheduler.onRegion(read.world(), chunkX, chunkZ, () -> redraw(islandId, read, chunk))));
    }

    public void opened(IslandId islandId, ChunkPos chunk) {
        redrawAround(islandId, List.of(chunk));
    }

    public void closed(IslandId islandId, List<ChunkPos> chunks) {
        redrawAround(islandId, chunks);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        painter.unloaded(event.getChunk());
    }

    void clicked(Player player, String owner, ChunkPos chunk, Location at) {
        org.bukkit.World where = at.getWorld();
        if (where == null || !worlds.test(where.getName())) {
            return;
        }
        Optional<Island> island = islandAt(at);
        Optional<ProfileId> profile = activeProfile.apply(player.getUniqueId());
        boolean member = island.isPresent()
                && island.get().id().value().toString().equals(owner)
                && profile.isPresent()
                && island.get().isMember(profile.get());
        if (!member) {
            messages.send(player, "chunkblock.sign_not_yours");
            return;
        }
        open.accept(player, chunk);
    }

    static Optional<Spot> spot(ChunkPos closed, ChunkTerritory territory, double y) {
        Set<ChunkPos> open = territory.open();
        double left = closed.x() * 16.0;
        double top = closed.z() * 16.0;
        List<Side> sides = List.of(
                new Side(new ChunkPos(closed.x() - 1, closed.z()), new Spot(left + 1, y, top + 8)),
                new Side(new ChunkPos(closed.x() + 1, closed.z()), new Spot(left + 15, y, top + 8)),
                new Side(new ChunkPos(closed.x(), closed.z() - 1), new Spot(left + 8, y, top + 1)),
                new Side(new ChunkPos(closed.x(), closed.z() + 1), new Spot(left + 8, y, top + 15)));
        ChunkPos origin = territory.origin();
        return sides.stream()
                .filter(side -> open.contains(side.beside()))
                .min(Comparator.comparingInt((Side side) -> ChunkTiers.ring(origin, side.beside())))
                .map(Side::spot);
    }

    private record Side(ChunkPos beside, Spot spot) {}

    Component text(Audience viewer, IslandId islandId, ChunkTerritory territory, ChunkPos chunk) {
        String tier = messages.words(
                viewer, tiers.of(islandId, territory.origin(), chunk).name());
        return messages.render(viewer, "chunkblock.sign", Placeholder.unparsed("tier", tier));
    }

    void redraw(IslandId islandId, Place place, ChunkPos chunk) {
        World world = Bukkit.getWorld(place.world());
        if (world == null || !world.isChunkLoaded(chunk.x(), chunk.z())) {
            return;
        }
        String owner = islandId.value().toString();
        painter.clear(world.getChunkAt(chunk.x(), chunk.z()), owner);
        Optional<ChunkTerritory> territory = service.inMemory(islandId);
        if (territory.isEmpty() || territory.get().placeFor(chunk, place.bounds()) != ChunkTerritory.Unlock.UNLOCKED) {
            return;
        }
        ChunkTerritory held = territory.get();
        spot(chunk, held, place.y())
                .ifPresent(spot -> painter.draw(
                        world,
                        owner,
                        chunk,
                        spot,
                        viewer -> text(viewer, islandId, held, chunk),
                        player -> clicked(player, owner, chunk, new Location(world, spot.x(), spot.y(), spot.z()))));
    }

    private void redrawAround(IslandId islandId, List<ChunkPos> chunks) {
        placeOf(islandId).ifPresent(place -> {
            Set<ChunkPos> all = new LinkedHashSet<>();
            for (ChunkPos chunk : chunks) {
                all.add(chunk);
                all.addAll(chunk.neighbours());
            }
            for (ChunkPos each : all) {
                scheduler.onRegion(place.world(), each.x(), each.z(), () -> redraw(islandId, place, each));
            }
        });
    }

    private Optional<Place> placeOf(IslandId islandId) {
        Place known = places.get(islandId);
        if (known != null) {
            return Optional.of(known);
        }
        Optional<Place> read = locationOf
                .apply(islandId)
                .map(location -> new Place(location.worldName(), location.bounds(), location.spawnY()));
        read.ifPresent(place -> places.put(islandId, place));
        return read;
    }

    public void forget(IslandId islandId) {
        places.remove(islandId);
    }

    public void guarding(java.util.function.Predicate<String> guarded) {
        this.worlds = Objects.requireNonNull(guarded, "guarded must not be null");
    }

    private Optional<Island> islandAt(Location at) {
        org.bukkit.World world = at.getWorld();
        return world == null || !worlds.test(world.getName()) ? Optional.empty() : islands.findIslandAt(at);
    }
}
