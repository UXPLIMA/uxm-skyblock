package com.uxplima.uxmskyblock.core.application.preset;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.biome.IslandBiome;
import com.uxplima.uxmskyblock.core.domain.preset.StarterPreset;
import org.jspecify.annotations.Nullable;

public final class StarterPresetCatalog {

    public static final StarterPreset CLASSIC = new StarterPreset(
            "classic",
            "@presets.classic.name",
            "@presets.classic.description",
            "schematics/classic.schem",
            IslandBiome.PLAINS);

    public static final StarterPreset DESERT = new StarterPreset(
            "desert",
            "@presets.desert.name",
            "@presets.desert.description",
            "schematics/desert.schem",
            IslandBiome.DESERT);

    public static final StarterPreset NETHER = new StarterPreset(
            "nether",
            "@presets.nether.name",
            "@presets.nether.description",
            "schematics/nether.schem",
            IslandBiome.NETHER_WASTES);

    public static final StarterPreset CAVE = new StarterPreset(
            "cave", "@presets.cave.name", "@presets.cave.description", "schematics/cave.schem", IslandBiome.PLAINS);

    public static List<StarterPreset> shipped() {
        return List.of(CLASSIC, DESERT, NETHER, CAVE);
    }

    private final Map<String, StarterPreset> presets;
    private final StarterPreset defaultPreset;

    public StarterPresetCatalog() {
        this(shipped(), CLASSIC.id());
    }

    public StarterPresetCatalog(List<StarterPreset> presets, String defaultId) {
        Objects.requireNonNull(presets, "presets must not be null");
        Objects.requireNonNull(defaultId, "defaultId must not be null");
        if (presets.isEmpty()) {
            throw new IllegalArgumentException("A server with no starter preset has no way to make an island");
        }
        Map<String, StarterPreset> map = new LinkedHashMap<>();
        for (StarterPreset preset : presets) {
            map.put(key(preset.id()), preset);
        }
        this.presets = Collections.unmodifiableMap(map);
        StarterPreset named = map.get(key(defaultId));
        this.defaultPreset = named != null ? named : presets.get(0);
    }

    public List<StarterPreset> allPresets() {
        return List.copyOf(presets.values());
    }

    public Optional<StarterPreset> findById(@Nullable String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(presets.get(key(id)));
    }

    public StarterPreset defaultPreset() {
        return defaultPreset;
    }

    private static String key(String id) {
        return id.toLowerCase(Locale.ROOT).trim();
    }
}
