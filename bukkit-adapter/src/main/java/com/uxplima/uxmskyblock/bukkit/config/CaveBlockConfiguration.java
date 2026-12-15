package com.uxplima.uxmskyblock.bukkit.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.domain.cave.CavePlan;
import com.uxplima.uxmskyblock.core.domain.cave.OreTable;
import org.spongepowered.configurate.ConfigurationNode;

public record CaveBlockConfiguration(
        boolean enabled,
        CavePlan.Shape shape,
        String shell,
        Map<String, Palette> palettes,
        Map<String, Structure> structures,
        Map<String, Zone> zones,
        Map<String, Pool> pools) {

    public static final String OVERWORLD = "overworld";
    public static final String NETHER = "the_nether";
    public static final String END = "the_end";

    private static final Logger LOGGER = Logger.getLogger(CaveBlockConfiguration.class.getName());

    public record Palette(
            String rock, OreTable ores, String deepRock, int deepBelow, OreTable deepOres, double richer) {

        public Palette {
            Objects.requireNonNull(rock, "rock must not be null");
            Objects.requireNonNull(ores, "ores must not be null");
            Objects.requireNonNull(deepRock, "deepRock must not be null");
            Objects.requireNonNull(deepOres, "deepOres must not be null");
            if (!(richer >= 0)) {
                throw new IllegalArgumentException("richer must not be below 0");
            }
        }

        public Palette(String rock, OreTable ores, String deepRock, int deepBelow, OreTable deepOres) {
            this(rock, ores, deepRock, deepBelow, deepOres, 0);
        }

        public static Palette plain(String rock, OreTable ores) {
            return new Palette(rock, ores, rock, Integer.MAX_VALUE, ores);
        }

        public double scaleAt(int depth, int below) {
            return 1 + richer * Math.clamp((double) depth / below, 0, 1);
        }
    }

    public record Structure(
            List<String> templates, int count, int distance, int depth, List<String> loot, String spawner) {

        public Structure {
            templates = List.copyOf(templates);
            loot = List.copyOf(loot);
            Objects.requireNonNull(spawner, "spawner must not be null");
            if (count < 0 || distance < 0) {
                throw new IllegalArgumentException("count and distance must not be negative");
            }
        }
    }

    public record Zone(
            String biome,
            boolean deep,
            OreTable floor,
            OreTable onFloor,
            OreTable ceiling,
            OreTable underCeiling,
            List<String> dimensions) {

        public Zone {
            Objects.requireNonNull(biome, "biome must not be null");
            Objects.requireNonNull(floor, "floor must not be null");
            Objects.requireNonNull(onFloor, "on-floor must not be null");
            Objects.requireNonNull(ceiling, "ceiling must not be null");
            Objects.requireNonNull(underCeiling, "under-ceiling must not be null");
            dimensions = List.copyOf(dimensions);
        }
    }

    public record Pool(
            String block, int count, int radius, double fill, int depthFrom, int depthTo, List<String> dimensions) {

        public Pool {
            Objects.requireNonNull(block, "block must not be null");
            dimensions = List.copyOf(dimensions);
            if (count < 0 || radius < 1 || !(fill >= 0 && fill <= 1) || depthTo < depthFrom) {
                throw new IllegalArgumentException(
                        "count must not be negative, radius must be above 0, fill from 0 to 1,"
                                + " and depth-to not above depth-from");
            }
        }
    }

    public static final Map<String, Pool> SHIPPED_POOLS = Map.of(
            "lake", new Pool("WATER", 3, 4, 0.5, 2, 16, List.of(OVERWORLD)),
            "lava", new Pool("LAVA", 2, 2, 1, 10, 20, List.of(OVERWORLD, NETHER)));

    public static final Map<String, Zone> SHIPPED_ZONES = Map.of(
            "lush",
            new Zone(
                    "lush_caves",
                    false,
                    ores("MOSS_BLOCK:0.8", "CLAY:0.08"),
                    ores("MOSS_CARPET:0.25", "AZALEA:0.04", "FLOWERING_AZALEA:0.03", "SHORT_GRASS:0.1"),
                    ores("MOSS_BLOCK:0.5"),
                    ores("CAVE_VINES:0.12", "SPORE_BLOSSOM:0.01"),
                    List.of(OVERWORLD)),
            "dripstone",
            new Zone(
                    "dripstone_caves",
                    false,
                    ores("DRIPSTONE_BLOCK:0.6"),
                    ores("POINTED_DRIPSTONE:0.15"),
                    ores("DRIPSTONE_BLOCK:0.6"),
                    ores("POINTED_DRIPSTONE:0.2"),
                    List.of(OVERWORLD)),
            "deep_dark",
            new Zone(
                    "deep_dark",
                    true,
                    ores("SCULK:0.7"),
                    ores("SCULK_SENSOR:0.02", "SCULK_SHRIEKER:0.005"),
                    ores("SCULK:0.3"),
                    OreTable.NONE,
                    List.of(OVERWORLD)));

    public static final Map<String, Structure> SHIPPED_STRUCTURES = Map.of(
            "dungeon",
            new Structure(
                    List.of("schematic:cave_dungeon"), 1, 16, 10, List.of("minecraft:chests/simple_dungeon"), "zombie"),
            "mineshaft",
            new Structure(
                    List.of("schematic:cave_mineshaft"), 2, 18, 3, List.of("minecraft:chests/abandoned_mineshaft"), ""),
            "geode",
            new Structure(List.of("schematic:cave_geode"), 1, 20, 16, List.of(), ""),
            "trial_chamber",
            new Structure(
                    List.of("schematic:cave_trial_chamber"),
                    1,
                    18,
                    20,
                    List.of("minecraft:chests/trial_chambers/reward"),
                    "breeze"));

    public CaveBlockConfiguration(boolean enabled, CavePlan.Shape shape, String shell, Map<String, Palette> palettes) {
        this(enabled, shape, shell, palettes, SHIPPED_STRUCTURES, SHIPPED_ZONES);
    }

    public CaveBlockConfiguration(
            boolean enabled,
            CavePlan.Shape shape,
            String shell,
            Map<String, Palette> palettes,
            Map<String, Structure> structures) {
        this(enabled, shape, shell, palettes, structures, SHIPPED_ZONES);
    }

    public CaveBlockConfiguration(
            boolean enabled,
            CavePlan.Shape shape,
            String shell,
            Map<String, Palette> palettes,
            Map<String, Structure> structures,
            Map<String, Zone> zones) {
        this(enabled, shape, shell, palettes, structures, zones, SHIPPED_POOLS);
    }

    public List<Pool> poolsOf(String dimension) {
        return pools.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .filter(pool -> pool.dimensions().contains(dimension))
                .toList();
    }

    public List<Zone> zonesOf(String dimension) {
        return zones.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .filter(zone -> zone.dimensions().contains(dimension))
                .toList();
    }

    public CaveBlockConfiguration {
        structures = Map.copyOf(structures);
        zones = Map.copyOf(zones);
        pools = Map.copyOf(pools);
        Objects.requireNonNull(shape, "shape must not be null");
        Objects.requireNonNull(shell, "shell must not be null");
        palettes = Map.copyOf(palettes);
        if (!palettes.containsKey(OVERWORLD)) {
            throw new IllegalArgumentException("the overworld's rock must be named");
        }
    }

    public Palette palette(String dimension) {
        Palette named = palettes.get(dimension);
        return named != null ? named : Objects.requireNonNull(palettes.get(OVERWORLD));
    }

    public static CaveBlockConfiguration defaultConfiguration() {
        return new CaveBlockConfiguration(
                true,
                CavePlan.Shape.SHIPPED,
                "BEDROCK",
                Map.of(
                        OVERWORLD,
                        new Palette(
                                "STONE",
                                ores(
                                        "COAL_ORE:0.014",
                                        "IRON_ORE:0.009",
                                        "COPPER_ORE:0.008",
                                        "GOLD_ORE:0.002:6",
                                        "REDSTONE_ORE:0.004:4",
                                        "LAPIS_ORE:0.002:4",
                                        "EMERALD_ORE:0.0004:8"),
                                "DEEPSLATE",
                                12,
                                ores(
                                        "DEEPSLATE_IRON_ORE:0.008",
                                        "DEEPSLATE_GOLD_ORE:0.004",
                                        "DEEPSLATE_REDSTONE_ORE:0.006",
                                        "DEEPSLATE_LAPIS_ORE:0.003",
                                        "DEEPSLATE_DIAMOND_ORE:0.0015:16"),
                                1),
                        NETHER,
                        new Palette(
                                "NETHERRACK",
                                ores("NETHER_QUARTZ_ORE:0.016", "NETHER_GOLD_ORE:0.008", "ANCIENT_DEBRIS:0.0004:12"),
                                "NETHERRACK",
                                Integer.MAX_VALUE,
                                ores("NETHER_QUARTZ_ORE:0.016", "NETHER_GOLD_ORE:0.008", "ANCIENT_DEBRIS:0.0004:12"),
                                1),
                        END,
                        Palette.plain("END_STONE", OreTable.NONE)));
    }

    public static CaveBlockConfiguration load(ConfigurationNode root) {
        CaveBlockConfiguration shipped = defaultConfiguration();
        CavePlan.Shape shape;
        try {
            ConfigurationNode size = root.node("size");
            ConfigurationNode room = root.node("room");
            ConfigurationNode tunnels = root.node("tunnels");
            ConfigurationNode ravines = root.node("ravines");
            CavePlan.Shape s = CavePlan.Shape.SHIPPED;
            shape = new CavePlan.Shape(
                    size.node("radius").getInt(s.radius()),
                    size.node("below").getInt(s.below()),
                    size.node("above").getInt(s.above()),
                    room.node("radius").getInt(s.room()),
                    tunnels.node("count").getInt(s.tunnels()),
                    tunnels.node("length").getInt(s.tunnelLength()),
                    ravines.node("count").getInt(s.ravines()),
                    ravines.node("length").getInt(s.ravineLength()),
                    ravines.node("depth").getInt(s.ravineDepth()));
        } catch (IllegalArgumentException e) {
            LOGGER.warning(() -> "modules/caveblock.conf: " + e.getMessage() + ". The shipped shape is used.");
            shape = CavePlan.Shape.SHIPPED;
        }
        Map<String, Palette> palettes = new java.util.HashMap<>(shipped.palettes());
        ConfigurationNode written = root.node("palettes");
        for (Map.Entry<Object, ? extends ConfigurationNode> entry :
                written.childrenMap().entrySet()) {
            String dimension = String.valueOf(entry.getKey()).trim().toLowerCase(Locale.ROOT);
            Palette fallback = shipped.palette(dimension);
            try {
                palettes.put(dimension, palette(entry.getValue(), fallback));
            } catch (IllegalArgumentException e) {
                LOGGER.warning(() -> "modules/caveblock.conf palettes." + dimension + ": " + e.getMessage()
                        + ". The shipped rock is used.");
            }
        }
        return new CaveBlockConfiguration(
                root.node("enabled").getBoolean(true),
                shape,
                root.node("shell").getString(shipped.shell()).trim().toUpperCase(Locale.ROOT),
                palettes,
                structures(root.node("structures")),
                zones(root.node("zones")),
                pools(root.node("pools")));
    }

    private static Map<String, Pool> pools(ConfigurationNode written) {
        Map<String, Pool> all = new java.util.LinkedHashMap<>(SHIPPED_POOLS);
        for (Map.Entry<Object, ? extends ConfigurationNode> entry :
                written.childrenMap().entrySet()) {
            String name = String.valueOf(entry.getKey()).trim().toLowerCase(Locale.ROOT);
            ConfigurationNode node = entry.getValue();
            Pool shipped = SHIPPED_POOLS.getOrDefault(name, new Pool("WATER", 1, 3, 0.5, 2, 16, List.of(OVERWORLD)));
            try {
                all.put(
                        name,
                        new Pool(
                                node.node("block")
                                        .getString(shipped.block())
                                        .trim()
                                        .toUpperCase(Locale.ROOT),
                                node.node("count").getInt(shipped.count()),
                                node.node("radius").getInt(shipped.radius()),
                                node.node("fill").getDouble(shipped.fill()),
                                node.node("depth-from").getInt(shipped.depthFrom()),
                                node.node("depth-to").getInt(shipped.depthTo()),
                                AcidIslandConfiguration.strings(node.node("dimensions"), shipped.dimensions()).stream()
                                        .map(dimension -> dimension.trim().toLowerCase(Locale.ROOT))
                                        .toList()));
            } catch (IllegalArgumentException e) {
                all.remove(name);
                LOGGER.warning(
                        () -> "modules/caveblock.conf pools." + name + ": " + e.getMessage() + ". It is left out.");
            }
        }
        return all;
    }

    private static Map<String, Zone> zones(ConfigurationNode written) {
        Map<String, Zone> all = new java.util.LinkedHashMap<>(SHIPPED_ZONES);
        for (Map.Entry<Object, ? extends ConfigurationNode> entry :
                written.childrenMap().entrySet()) {
            String name = String.valueOf(entry.getKey()).trim().toLowerCase(Locale.ROOT);
            ConfigurationNode node = entry.getValue();
            Zone shipped = SHIPPED_ZONES.getOrDefault(
                    name,
                    new Zone(
                            "", false, OreTable.NONE, OreTable.NONE, OreTable.NONE, OreTable.NONE, List.of(OVERWORLD)));
            try {
                all.put(
                        name,
                        new Zone(
                                node.node("biome")
                                        .getString(shipped.biome())
                                        .trim()
                                        .toLowerCase(Locale.ROOT),
                                node.node("deep").getBoolean(shipped.deep()),
                                oresOf(node.node("floor"), shipped.floor()),
                                oresOf(node.node("on-floor"), shipped.onFloor()),
                                oresOf(node.node("ceiling"), shipped.ceiling()),
                                oresOf(node.node("under-ceiling"), shipped.underCeiling()),
                                AcidIslandConfiguration.strings(node.node("dimensions"), shipped.dimensions()).stream()
                                        .map(dimension -> dimension.trim().toLowerCase(Locale.ROOT))
                                        .toList()));
            } catch (IllegalArgumentException e) {
                all.remove(name);
                LOGGER.warning(
                        () -> "modules/caveblock.conf zones." + name + ": " + e.getMessage() + ". It is left out.");
            }
        }
        return all;
    }

    private static Map<String, Structure> structures(ConfigurationNode written) {
        Map<String, Structure> all = new java.util.LinkedHashMap<>(SHIPPED_STRUCTURES);
        for (Map.Entry<Object, ? extends ConfigurationNode> entry :
                written.childrenMap().entrySet()) {
            String name = String.valueOf(entry.getKey()).trim().toLowerCase(Locale.ROOT);
            ConfigurationNode node = entry.getValue();
            Structure shipped =
                    SHIPPED_STRUCTURES.getOrDefault(name, new Structure(List.of(), 1, 16, 8, List.of(), ""));
            try {
                all.put(
                        name,
                        new Structure(
                                AcidIslandConfiguration.strings(node.node("templates"), shipped.templates()),
                                node.node("count").getInt(shipped.count()),
                                node.node("distance").getInt(shipped.distance()),
                                node.node("depth").getInt(shipped.depth()),
                                AcidIslandConfiguration.strings(node.node("loot"), shipped.loot()),
                                node.node("spawner")
                                        .getString(shipped.spawner())
                                        .trim()
                                        .toLowerCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                all.remove(name);
                LOGGER.warning(() ->
                        "modules/caveblock.conf structures." + name + ": " + e.getMessage() + ". It is left out.");
            }
        }
        return all;
    }

    private static Palette palette(ConfigurationNode node, Palette fallback) {
        String rock = node.node("rock").getString(fallback.rock()).trim().toUpperCase(Locale.ROOT);
        OreTable ores = oresOf(node.node("ores"), fallback.ores());
        double richer = node.node("richer").getDouble(fallback.richer());
        if (node.node("deep-rock").virtual() && fallback.deepBelow() == Integer.MAX_VALUE) {
            return new Palette(rock, ores, rock, Integer.MAX_VALUE, ores, richer);
        }
        return new Palette(
                rock,
                ores,
                node.node("deep-rock").getString(fallback.deepRock()).trim().toUpperCase(Locale.ROOT),
                node.node("deep-below").getInt(fallback.deepBelow()),
                oresOf(node.node("deep-ores"), fallback.deepOres()),
                richer);
    }

    private static OreTable oresOf(ConfigurationNode node, OreTable fallback) {
        if (node.virtual()) {
            return fallback;
        }
        List<OreTable.Ore> read = new ArrayList<>();
        for (ConfigurationNode child : node.childrenList()) {
            read.add(OreTable.Ore.parse(child.getString("")));
        }
        return new OreTable(read);
    }

    private static OreTable ores(String... written) {
        List<OreTable.Ore> read = new ArrayList<>();
        for (String line : written) {
            read.add(OreTable.Ore.parse(line));
        }
        return new OreTable(read);
    }
}
