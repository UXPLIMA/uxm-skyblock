package com.uxplima.uxmskyblock.bukkit.chunkblock;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.menu.MenuRow;
import com.uxplima.uxmskyblock.bukkit.menu.SkyblockMenuEngine;
import com.uxplima.uxmskyblock.core.application.chunkblock.ChunkBlockService;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkPos;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkTerritory;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import org.jspecify.annotations.Nullable;

public final class ChunkBlockPanel {

    public static final String MENU = "island-chunks";

    private final ChunkBlockService service;
    private final IslandStoragePort islands;
    private final SchedulerPort scheduler;
    private final Messages messages;
    private final Function<UUID, Optional<ProfileId>> activeProfile;
    private final BiFunction<IslandId, ProfileId, Long> levelOf;
    private @Nullable SkyblockMenuEngine engine;
    private @Nullable ChunkPurchase purchase;
    private @Nullable ChunkWindow window;

    public ChunkBlockPanel(
            ChunkBlockService service,
            IslandStoragePort islands,
            SchedulerPort scheduler,
            Messages messages,
            Function<UUID, Optional<ProfileId>> activeProfile,
            BiFunction<IslandId, ProfileId, Long> levelOf) {
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.islands = Objects.requireNonNull(islands, "islands must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.activeProfile = Objects.requireNonNull(activeProfile, "activeProfile must not be null");
        this.levelOf = Objects.requireNonNull(levelOf, "levelOf must not be null");
    }

    public void useMenuEngine(@Nullable SkyblockMenuEngine engine) {
        this.engine = engine;
    }

    public void usePurchase(@Nullable ChunkPurchase purchase) {
        this.purchase = purchase;
    }

    public @Nullable ChunkPurchase purchase() {
        return purchase;
    }

    public void useWindow(@Nullable ChunkWindow window) {
        this.window = window;
        if (window != null) {
            window.afterOpening(this::open);
        }
    }

    private volatile java.util.function.Function<String, Optional<ChunkBlockPanel>> elsewhere =
            world -> Optional.empty();

    public void useElsewhere(java.util.function.Function<String, Optional<ChunkBlockPanel>> panels) {
        this.elsewhere = Objects.requireNonNull(panels, "panels must not be null");
    }

    private Optional<ChunkBlockPanel> theirs(Player player) {
        Location at = player.getLocation();
        return at == null || at.getWorld() == null
                ? Optional.empty()
                : elsewhere.apply(at.getWorld().getName());
    }

    public void open(Player player) {
        Optional<ChunkBlockPanel> other = theirs(player);
        if (other.isPresent()) {
            other.get().open(player);
            return;
        }
        withIsland(player, (islandId, profile) -> {
            Optional<ChunkTerritory> territory = service.territory(islandId);
            if (territory.isEmpty()) {
                tell(player, "chunkblock.not_chunkblock");
                return;
            }
            long level = levelOf.apply(islandId, profile);
            Map<String, String> values = values(territory.get(), level);
            ChunkWindow chunks = this.window;
            Optional<Island> island = chunks == null ? Optional.empty() : islands.findIslandById(islandId);
            List<MenuRow> frontier = chunks == null || island.isEmpty()
                    ? List.of()
                    : chunks.frontierRows(player, islandId, island.get().bounds());
            scheduler.onEntity(new PlayerUuid(player.getUniqueId()), () -> show(player, values, frontier));
        });
    }

    public void unlockFaced(Player player) {
        Optional<ChunkBlockPanel> other = theirs(player);
        if (other.isPresent()) {
            other.get().unlockFaced(player);
            return;
        }
        Location at = player.getLocation();
        if (at == null) {
            return;
        }
        ChunkPos faced = faced(at);
        ChunkPurchase grades = this.purchase;
        if (grades != null) {
            grades.payAll(player, faced, () -> {});
            return;
        }
        withIsland(player, (islandId, profile) -> {
            Optional<Island> island = islands.findIslandById(islandId);
            if (island.isEmpty()) {
                tell(player, "error.no_island");
                return;
            }
            long level = levelOf.apply(islandId, profile);
            ChunkBlockService.UnlockResult result =
                    service.unlock(islandId, faced, island.get().bounds(), level);
            TagResolver next = Placeholder.unparsed("island_level", Long.toString(result.nextRequirement()));
            switch (result.outcome()) {
                case UNLOCKED -> tell(player, "chunkblock.unlocked", next);
                case ALREADY_OPEN -> tell(player, "chunkblock.already_open");
                case NOT_BESIDE_TERRITORY -> tell(player, "chunkblock.not_beside");
                case OUTSIDE_ISLAND -> tell(player, "chunkblock.outside_island");
                case LEVEL_TOO_LOW ->
                    tell(
                            player,
                            "chunkblock.level_too_low",
                            next,
                            Placeholder.unparsed("current", Long.toString(level)));
                case NOT_CHUNKBLOCK -> tell(player, "chunkblock.not_chunkblock");
                case TAKEN -> tell(player, "chunkblock.taken");
            }
        });
    }

    static ChunkPos faced(Location at) {
        ChunkPos here = ChunkPos.ofBlock(at.getBlockX(), at.getBlockZ());
        int quarter = Math.floorMod(Math.round(at.getYaw() / 90.0f), 4);
        return switch (quarter) {
            case 0 -> new ChunkPos(here.x(), here.z() + 1);
            case 1 -> new ChunkPos(here.x() - 1, here.z());
            case 2 -> new ChunkPos(here.x(), here.z() - 1);
            default -> new ChunkPos(here.x() + 1, here.z());
        };
    }

    public Map<String, String> values(ChunkTerritory territory, long level) {
        long next = territory.nextRequirement(service.rules());
        Map<String, String> values = new LinkedHashMap<>();
        values.put("open_chunks", Integer.toString(territory.size()));
        values.put("next_level", Long.toString(next));
        values.put("island_level", Long.toString(level));
        values.put("levels_to_go", Long.toString(Math.max(0, next - level)));
        return values;
    }

    public @Nullable String placeholder(UUID islandId, String name) {
        Objects.requireNonNull(name, "name must not be null");
        Optional<ChunkTerritory> held = service.inMemory(IslandId.of(islandId));
        return switch (name) {
            case "is_chunkblock" -> Boolean.toString(held.isPresent());
            case "open_chunks" -> held.map(t -> Integer.toString(t.size())).orElse("");
            case "next_level" ->
                held.map(t -> Long.toString(t.nextRequirement(service.rules()))).orElse("");
            default -> null;
        };
    }

    void show(Player player, Map<String, String> values) {
        show(player, values, List.of());
    }

    void show(Player player, Map<String, String> values, List<MenuRow> frontier) {
        SkyblockMenuEngine menus = this.engine;
        if (menus != null && menus.open(player, MENU, values, Map.of(ChunkWindow.FRONTIER, frontier))) {
            return;
        }
        TagResolver.Builder tags = TagResolver.builder();
        values.forEach((name, value) -> tags.resolver(Placeholder.unparsed(name, value)));
        messages.send(player, "chunkblock.standing", tags.build());
    }

    private void withIsland(Player player, IslandTask task) {
        Optional<ProfileId> profile = activeProfile.apply(player.getUniqueId());
        if (profile.isEmpty()) {
            messages.send(player, "error.session_not_active");
            return;
        }
        scheduler.async(() -> {
            Optional<IslandId> islandId = islands.findIslandIdByProfileId(profile.get());
            if (islandId.isEmpty()) {
                tell(player, "error.no_island");
                return;
            }
            task.run(islandId.get(), profile.get());
        });
    }

    private void tell(Player player, String key, TagResolver... resolvers) {
        scheduler.onEntity(new PlayerUuid(player.getUniqueId()), () -> messages.send(player, key, resolvers));
    }

    @FunctionalInterface
    private interface IslandTask {
        void run(IslandId islandId, ProfileId profile);
    }
}
