package com.uxplima.uxmskyblock.core.application.recycle;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.function.Function;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;
import com.uxplima.uxmskyblock.core.domain.recycle.IslandFootprint;

public final class IslandWipeAreas {

    private final IslandFootprintPort footprints;
    private final Function<IslandId, OptionalInt> grownTo;
    private final int margin;

    public IslandWipeAreas(IslandFootprintPort footprints, Function<IslandId, OptionalInt> grownTo, int margin) {
        this.footprints = Objects.requireNonNull(footprints, "footprints must not be null");
        this.grownTo = Objects.requireNonNull(grownTo, "grownTo must not be null");
        if (margin < 0) {
            throw new IllegalArgumentException("margin must not be negative: " + margin);
        }
        this.margin = margin;
    }

    public static IslandWipeAreas bordersOnly() {
        return new IslandWipeAreas(IslandFootprintPort.none(), island -> OptionalInt.empty(), 0);
    }

    public record Area(String world, IslandBounds bounds) {
        public Area {
            Objects.requireNonNull(world, "world must not be null");
            Objects.requireNonNull(bounds, "bounds must not be null");
        }
    }

    public List<Area> of(IslandId islandId, String world, IslandBounds bounds) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(world, "world must not be null");
        Objects.requireNonNull(bounds, "bounds must not be null");
        int grown = Math.max(bounds.radius(), grownTo.apply(islandId).orElse(0));
        Map<String, IslandFootprint> squares = new LinkedHashMap<>();
        keep(squares, new IslandFootprint(world, bounds.centerX(), bounds.centerZ(), grown));
        for (IslandFootprint footprint : footprints.of(islandId)) {
            boolean sameCentre = footprint.centerX() == bounds.centerX() && footprint.centerZ() == bounds.centerZ();
            keep(squares, sameCentre ? footprint.atLeast(grown) : footprint);
        }
        List<Area> areas = new ArrayList<>(squares.size());
        for (IslandFootprint square : squares.values()) {
            areas.add(new Area(
                    square.world(),
                    IslandBounds.fromCenterAndRadius(
                            square.centerX(), square.centerZ(), Math.max(1, square.radius() + margin))));
        }
        return List.copyOf(areas);
    }

    public void cleared(IslandId islandId) {
        footprints.forget(Objects.requireNonNull(islandId, "islandId must not be null"));
    }

    private static void keep(Map<String, IslandFootprint> squares, IslandFootprint footprint) {
        String key = footprint.world() + "@" + footprint.centerX() + "," + footprint.centerZ();
        squares.merge(key, footprint, (held, fresh) -> held.atLeast(fresh.radius()));
    }
}
