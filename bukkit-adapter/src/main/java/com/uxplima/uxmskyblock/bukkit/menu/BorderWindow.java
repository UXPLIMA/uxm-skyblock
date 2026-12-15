package com.uxplima.uxmskyblock.bukkit.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.uxplima.uxmskyblock.bukkit.boundary.BorderChoice;
import com.uxplima.uxmskyblock.bukkit.boundary.BorderColour;
import com.uxplima.uxmskyblock.bukkit.boundary.IslandEdges;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.wall.WallConfiguration;
import com.uxplima.uxmskyblock.bukkit.wall.WallStyle;
import com.uxplima.uxmskyblock.core.application.boundary.IslandBoundaryService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import org.jspecify.annotations.Nullable;

public final class BorderWindow {

    public static final String FILE = "island-border";

    static final String TOGGLE = "skyblock:border-toggle";

    static final String COLOUR = "skyblock:border-colour";

    static final String EDGES = "skyblock:edge-styles";

    static final String EDGE = "skyblock:edge-choose";

    public record Own(IslandId island, boolean mayChoose) {
        public Own {
            Objects.requireNonNull(island, "island must not be null");
        }
    }

    private final Messages messages;
    private final Supplier<@Nullable IslandBoundaryService> boundaries;
    private volatile @Nullable SkyblockMenuEngine engine;
    private volatile @Nullable IslandEdges edges;
    private volatile @Nullable SchedulerPort scheduler;
    private volatile Function<UUID, Optional<Own>> own = player -> Optional.empty();

    public BorderWindow(Messages messages, Supplier<@Nullable IslandBoundaryService> boundaries) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.boundaries = Objects.requireNonNull(boundaries, "boundaries must not be null");
    }

    public void useMenuEngine(@Nullable SkyblockMenuEngine engine) {
        this.engine = engine;
        if (engine == null) {
            return;
        }
        engine.action(TOGGLE, ctx -> {
            toggle(ctx.player());
            reopen(ctx.player());
        });
        engine.handedList(EDGES);
        engine.action(
                EDGE, ctx -> MenuRow.handle(ctx.context(), String.class).ifPresent(way -> choose(ctx.player(), way)));
        engine.action(
                COLOUR,
                ctx -> BorderColour.of(ctx.arg()).ifPresent(colour -> {
                    paint(ctx.player(), colour);
                    reopen(ctx.player());
                }));
    }

    public void useEdges(IslandEdges edges, Function<UUID, Optional<Own>> own, SchedulerPort scheduler) {
        this.edges = Objects.requireNonNull(edges, "edges must not be null");
        this.own = Objects.requireNonNull(own, "own must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
    }

    public boolean show(Player player) {
        Objects.requireNonNull(player, "player must not be null");
        SkyblockMenuEngine current = this.engine;
        IslandEdges known = this.edges;
        SchedulerPort tasks = this.scheduler;
        if (current == null) {
            return false;
        }
        if (known == null || tasks == null) {
            return current.open(player, FILE, valuesOf(player), Map.of(EDGES, List.of()));
        }
        if (!current.has(FILE)) {
            return false;
        }
        tasks.async(() -> {
            List<MenuRow> ways = edgeRows(player, known, own.apply(player.getUniqueId()));
            tasks.onEntity(
                    new PlayerUuid(player.getUniqueId()),
                    () -> current.open(player, FILE, valuesOf(player), Map.of(EDGES, ways)));
        });
        return true;
    }

    private void reopen(Player player) {
        SkyblockMenuEngine current = this.engine;
        if (current != null && current.showing(player, FILE)) {
            show(player);
        }
    }

    List<MenuRow> edgeRows(Player player, IslandEdges known, Optional<Own> mine) {
        if (mine.isEmpty() || !known.choosable(mine.get().island())) {
            return List.of();
        }
        String now = known.styleOf(mine.get().island());
        List<MenuRow> rows = new ArrayList<>();
        for (String way : known.choices()) {
            rows.add(new MenuRow(
                    Map.of(
                            "name", nameOf(player, way),
                            "state",
                                    messages.words(
                                            player,
                                            way.equals(now) ? "@menu.border.in_use" : "@menu.border.not_in_use"),
                            "material", materialOf(known, way)),
                    way));
        }
        return List.copyOf(rows);
    }

    void choose(Player player, String way) {
        IslandEdges known = this.edges;
        SchedulerPort tasks = this.scheduler;
        if (known == null || tasks == null) {
            return;
        }
        PlayerUuid uuid = new PlayerUuid(player.getUniqueId());
        tasks.async(() -> {
            Optional<Own> mine = own.apply(player.getUniqueId());
            String said;
            if (mine.isEmpty()) {
                said = "error.no_island";
            } else if (!known.choosable(mine.get().island())) {
                said = "border.edge_own";
            } else if (!mine.get().mayChoose()) {
                said = "border.edge_no_right";
            } else {
                said = known.choose(mine.get().island(), way) ? "border.edge_chosen" : "border.edge_unknown";
            }
            tasks.onEntity(uuid, () -> {
                messages.send(player, said, Placeholder.unparsed("edge", nameOf(player, way)));
                reopen(player);
            });
        });
    }

    String nameOf(Player player, String way) {
        return messages.named(player, "menu.border.edges", way, way);
    }

    static String materialOf(IslandEdges known, String way) {
        if (WallConfiguration.BORDER.equals(way)) {
            return "LIGHT_BLUE_STAINED_GLASS";
        }
        if (WallConfiguration.NONE.equals(way)) {
            return "BARRIER";
        }
        return known.wallStyle(way)
                .filter(style -> style.kind() == WallStyle.Kind.BLOCK)
                .map(style -> {
                    org.bukkit.Material block = org.bukkit.Material.matchMaterial(style.block());
                    return block != null && block.isItem() ? block.name() : "LIGHT_GRAY_STAINED_GLASS";
                })
                .orElse("LIGHT_GRAY_STAINED_GLASS");
    }

    public void toggle(Player player) {
        IslandBoundaryService service = boundaries.get();
        if (service == null) {
            messages.send(player, "border.disabled");
            return;
        }
        boolean shown = service.toggleBorder(new PlayerUuid(player.getUniqueId()));
        BorderChoice.keep(player, shown);
        messages.send(player, shown ? "border.enabled" : "border.turned_off");
    }

    void paint(Player player, BorderColour colour) {
        BorderChoice.keep(player, colour);
        IslandBoundaryService service = boundaries.get();
        if (service != null) {
            service.redrawBorder(new PlayerUuid(player.getUniqueId()));
        }
        messages.send(
                player,
                "command.border_color_success",
                Placeholder.unparsed("color", messages.words(player, nameOf(colour))));
    }

    Map<String, String> valuesOf(Player player) {
        Map<String, String> values = new HashMap<>();
        boolean hidden = BorderChoice.hidden(player);
        BorderColour current = BorderChoice.colour(player);
        values.put("border_state", messages.words(player, hidden ? "@menu.border.hidden" : "@menu.border.shown"));
        values.put("border_colour", messages.words(player, nameOf(current)));
        for (BorderColour colour : BorderColour.values()) {
            values.put(
                    "colour_" + colour.id(),
                    messages.words(player, colour == current ? "@menu.border.in_use" : "@menu.border.not_in_use"));
        }
        return Map.copyOf(values);
    }

    private static String nameOf(BorderColour colour) {
        return "@menu.border.colours." + colour.id();
    }
}
