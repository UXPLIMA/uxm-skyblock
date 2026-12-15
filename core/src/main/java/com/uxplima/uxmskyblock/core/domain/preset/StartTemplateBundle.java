package com.uxplima.uxmskyblock.core.domain.preset;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.dimension.DimensionId;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;

public record StartTemplateBundle(Map<DimensionId, StartTemplate> templates) {

    public static final String DIMENSION_PLATFORM = "uxm:dimension-platform";

    public static final int DEFAULT_HEIGHT = 64;

    public StartTemplateBundle {
        Objects.requireNonNull(templates, "templates must not be null");
        templates = Map.copyOf(new LinkedHashMap<>(templates));
    }

    public static StartTemplateBundle shipped() {
        StartTemplate platform = new StartTemplate(List.of(DIMENSION_PLATFORM), DEFAULT_HEIGHT);
        return new StartTemplateBundle(Map.of(DimensionId.THE_NETHER, platform, DimensionId.THE_END, platform));
    }

    public Optional<StartTemplate> resolve(DimensionId dimension) {
        Objects.requireNonNull(dimension, "dimension must not be null");
        return Optional.ofNullable(templates.get(dimension));
    }

    public Optional<Placement> placeIn(DimensionId dimension, IslandBounds bounds) {
        Objects.requireNonNull(bounds, "bounds must not be null");
        return resolve(dimension).map(template -> new Placement(dimension, bounds, template.height(), template));
    }

    public record Placement(DimensionId dimension, IslandBounds bounds, int height, StartTemplate template) {

        public Placement {
            Objects.requireNonNull(dimension, "dimension must not be null");
            Objects.requireNonNull(bounds, "bounds must not be null");
            Objects.requireNonNull(template, "template must not be null");
        }

        public int centerX() {
            return bounds.centerX();
        }

        public int centerZ() {
            return bounds.centerZ();
        }
    }
}
