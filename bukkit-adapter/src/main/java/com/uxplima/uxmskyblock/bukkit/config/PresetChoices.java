package com.uxplima.uxmskyblock.bukkit.config;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.bukkit.permissions.Permissible;

import com.uxplima.uxmskyblock.core.domain.gamemode.GameModeType;
import com.uxplima.uxmskyblock.core.domain.preset.StarterPreset;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.serialize.SerializationException;

public record PresetChoices(
        Map<String, Look> looks,
        WhenNoIsland whenNoIsland,
        boolean createAsks,
        Set<GameModeType> modes,
        PresetPreview preview) {

    public static final PresetChoices DEFAULT = new PresetChoices(Map.of(), WhenNoIsland.MENU, true);

    static final String EVERY_MODE = "all";

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(PresetChoices.class.getName());

    public enum WhenNoIsland {
        MENU,
        CREATE,
        HELP
    }

    public record Look(String icon, String permission, int order) {
        public Look {
            Objects.requireNonNull(icon, "icon must not be null");
            permission = Objects.requireNonNull(permission, "permission must not be null")
                    .strip();
        }

        public Look(String icon, String permission) {
            this(icon, permission, DEFAULT_ORDER);
        }
    }

    public static final int DEFAULT_ORDER = 1000;

    public PresetChoices {
        looks = Map.copyOf(Objects.requireNonNull(looks, "looks must not be null"));
        Objects.requireNonNull(whenNoIsland, "whenNoIsland must not be null");
        modes = Set.copyOf(Objects.requireNonNull(modes, "modes must not be null"));
        Objects.requireNonNull(preview, "preview must not be null");
    }

    public PresetChoices(
            Map<String, Look> looks, WhenNoIsland whenNoIsland, boolean createAsks, Set<GameModeType> modes) {
        this(looks, whenNoIsland, createAsks, modes, PresetPreview.SHIPPED);
    }

    public PresetChoices(Map<String, Look> looks, WhenNoIsland whenNoIsland, boolean createAsks) {
        this(looks, whenNoIsland, createAsks, Set.of());
    }

    public boolean offers(StarterPreset preset) {
        return modes.isEmpty() || modes.contains(preset.mode());
    }

    PresetChoices offeringEvery() {
        return new PresetChoices(looks, whenNoIsland, createAsks, Set.of(), preview);
    }

    public Look lookOf(String presetId) {
        Look look = looks.get(presetId);
        return look != null ? look : new Look(iconOf(presetId), "");
    }

    public java.util.List<StarterPreset> ordered(java.util.List<StarterPreset> presets) {
        java.util.List<StarterPreset> sorted = new java.util.ArrayList<>(presets);
        sorted.sort(java.util.Comparator.comparingInt(
                        (StarterPreset preset) -> lookOf(preset.id()).order())
                .thenComparing(StarterPreset::id));
        return java.util.List.copyOf(sorted);
    }

    public boolean allows(Permissible who, String presetId) {
        String node = lookOf(presetId).permission();
        return node.isEmpty() || who.hasPermission(node);
    }

    public static PresetChoices load(ConfigurationNode presets) {
        Objects.requireNonNull(presets, "presets must not be null");
        Map<String, Look> looks = new LinkedHashMap<>();
        for (var entry : presets.node("entries").childrenMap().entrySet()) {
            String id = String.valueOf(entry.getKey()).trim();
            ConfigurationNode preset = entry.getValue();
            looks.put(
                    id,
                    new Look(
                            preset.node("icon").getString(iconOf(id)).trim(),
                            preset.node("permission").getString(""),
                            preset.node("order").getInt(DEFAULT_ORDER)));
        }
        String written = presets.node("when-no-island").getString("menu");
        WhenNoIsland whenNoIsland;
        try {
            whenNoIsland = WhenNoIsland.valueOf(written.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            LOGGER.warning(() -> "presets.when-no-island is '" + written
                    + "', which is none of menu, create and help. A player with no island gets the window.");
            whenNoIsland = WhenNoIsland.MENU;
        }
        String create = presets.node("create-without-type").getString("menu").trim();
        if (!create.equalsIgnoreCase("menu") && !create.equalsIgnoreCase("default")) {
            LOGGER.warning(() -> "presets.create-without-type is '" + create
                    + "', which is neither menu nor default. /is create opens the window.");
        }
        return new PresetChoices(
                looks,
                whenNoIsland,
                !create.equalsIgnoreCase("default"),
                modesOf(presets),
                PresetPreview.load(presets.node("preview")));
    }

    private static Set<GameModeType> modesOf(ConfigurationNode presets) {
        ConfigurationNode node = presets.node("modes");
        if (node.virtual()) {
            return Set.of();
        }
        java.util.List<String> written;
        try {
            written = node.isList()
                    ? node.getList(String.class, java.util.List.of())
                    : java.util.List.of(node.getString(""));
        } catch (SerializationException unreadable) {
            LOGGER.warning(() -> "presets.modes cannot be read as a list of words, so every game mode is offered.");
            return Set.of();
        }
        Set<GameModeType> modes = EnumSet.noneOf(GameModeType.class);
        for (String word : written) {
            String mode = word.trim();
            if (mode.equalsIgnoreCase(EVERY_MODE)) {
                return Set.of();
            }
            try {
                modes.add(GameModeType.valueOf(mode.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException unknown) {
                LOGGER.warning(() -> "presets.modes names '" + mode + "', which is no game mode, so it is left out.");
            }
        }
        return modes;
    }

    static String iconOf(String presetId) {
        return switch (presetId) {
            case "desert" -> "SAND";
            case "nether" -> "NETHERRACK";
            case "cave" -> "DEEPSLATE";
            case "oneblock" -> "GRASS_BLOCK";
            case "chunkblock" -> "MOSS_BLOCK";
            case "acid_island" -> "SLIME_BLOCK";
            case "caveblock" -> "POINTED_DRIPSTONE";
            case "boxed" -> "COMPOSTER";
            case "poseidon" -> "PRISMARINE";
            case "poseidon_ruin" -> "CRACKED_STONE_BRICKS";
            case "poseidon_ruins" -> "MOSSY_STONE_BRICKS";
            case "stranger_realms" -> "CRYING_OBSIDIAN";
            case "parkour" -> "LIGHT_WEIGHTED_PRESSURE_PLATE";
            case "brix" -> "BRICKS";
            case "tradewinds" -> "OAK_BOAT";
            case "skygrid" -> "GLASS";
            default -> "OAK_SAPLING";
        };
    }
}
