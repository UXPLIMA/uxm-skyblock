package com.uxplima.uxmskyblock.bukkit.boundary;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.uxplima.uxmskyblock.bukkit.wall.WallConfiguration;
import com.uxplima.uxmskyblock.bukkit.wall.WallStyle;
import com.uxplima.uxmskyblock.core.application.boundary.IslandEdgePort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class IslandEdges {

    private final IslandEdgePort port;
    private final WallConfiguration walls;
    private final Predicate<IslandId> ownEdge;
    private final Map<IslandId, String> chosen = new ConcurrentHashMap<>();
    private final List<Consumer<IslandId>> changed = new CopyOnWriteArrayList<>();

    public IslandEdges(IslandEdgePort port, WallConfiguration walls, Predicate<IslandId> ownEdge) {
        this.port = Objects.requireNonNull(port, "port must not be null");
        this.walls = Objects.requireNonNull(walls, "walls must not be null");
        this.ownEdge = Objects.requireNonNull(ownEdge, "ownEdge must not be null");
    }

    public int prime() {
        Map<IslandId, String> all = port.findAll();
        chosen.putAll(all);
        return all.size();
    }

    public void whenChanged(Consumer<IslandId> listener) {
        changed.add(Objects.requireNonNull(listener, "listener must not be null"));
    }

    public String styleOf(IslandId island) {
        Objects.requireNonNull(island, "island must not be null");
        if (ownEdge.test(island)) {
            return WallConfiguration.NONE;
        }
        String choice = chosen.get(island);
        return choice != null && walls.edge(choice) ? choice : walls.island();
    }

    public boolean drawsBorder(IslandId island) {
        return WallConfiguration.BORDER.equals(styleOf(island));
    }

    public Optional<WallStyle> wallOf(IslandId island) {
        return Optional.ofNullable(walls.styles().get(styleOf(island)));
    }

    public Optional<WallStyle> wallStyle(String way) {
        return Optional.ofNullable(walls.styles().get(way));
    }

    public boolean choosable(IslandId island) {
        return !ownEdge.test(island);
    }

    public List<String> choices() {
        return walls.edges();
    }

    public boolean choose(IslandId island, String style) {
        Objects.requireNonNull(island, "island must not be null");
        Objects.requireNonNull(style, "style must not be null");
        if (!walls.edge(style) || !choosable(island)) {
            return false;
        }
        port.keep(island, style);
        chosen.put(island, style);
        changed.forEach(listener -> listener.accept(island));
        return true;
    }
}
