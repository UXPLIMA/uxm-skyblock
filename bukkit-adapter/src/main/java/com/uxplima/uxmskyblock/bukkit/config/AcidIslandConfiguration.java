package com.uxplima.uxmskyblock.bukkit.config;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.domain.hazard.AcidRules;
import org.spongepowered.configurate.ConfigurationNode;

public record AcidIslandConfiguration(
        boolean enabled,
        Sea sea,
        AcidRules rules,
        List<String> waterProtection,
        List<String> waterEffects,
        Purification purification,
        SeaLife seaLife,
        Armour armour,
        CleanWater cleanWater,
        Look look,
        Buried buried,
        Tide tide,
        Offerings offerings,
        Between between) {

    private static final Logger LOGGER = Logger.getLogger(AcidIslandConfiguration.class.getName());

    public record Sea(int belowIsland, int depth, int radius, String floor, Vents vents, double geyserChance, Bed bed) {

        public static final Sea SHIPPED = new Sea(2, 4, 64, "SANDSTONE", Vents.SHIPPED, 0.004, Bed.SHIPPED);

        public Sea {
            Objects.requireNonNull(floor, "floor must not be null");
            Objects.requireNonNull(vents, "vents must not be null");
            Objects.requireNonNull(bed, "bed must not be null");
            if (depth < 1 || radius < 1 || belowIsland < 0) {
                throw new IllegalArgumentException("the sea needs a depth and a radius of at least 1");
            }
            if (geyserChance < 0 || geyserChance + vents.chance() > 1) {
                throw new IllegalArgumentException("the vent and geyser chances must be between 0 and 1 together");
            }
        }

        public Sea(int belowIsland, int depth, int radius, String floor, Vents vents, double geyserChance) {
            this(belowIsland, depth, radius, floor, vents, geyserChance, Bed.FLAT);
        }

        public Sea(int belowIsland, int depth, int radius, String floor) {
            this(belowIsland, depth, radius, floor, Vents.NONE, 0);
        }
    }

    public record Bed(List<String> blocks, int thickness, int mounds) {

        public static final Bed SHIPPED =
                new Bed(List.of("SANDSTONE 6", "SMOOTH_SANDSTONE 2", "TUFF 2", "CLAY 1", "YELLOW_TERRACOTTA 1"), 3, 2);

        public static final Bed FLAT = new Bed(List.of(), 1, 0);

        public Bed {
            blocks = List.copyOf(blocks);
            if (thickness < 1 || thickness > 16 || mounds < 0 || mounds > 15) {
                throw new IllegalArgumentException("a floor is 1 to 16 thick and rises 0 to 15");
            }
        }
    }

    public record Buried(int sink, Map<String, PoseidonConfiguration.Wreck> groups) {

        public static final Buried SHIPPED = new Buried(
                2,
                Map.of(
                        "ruins",
                        new PoseidonConfiguration.Wreck(
                                List.of(
                                        "minecraft:underwater_ruin/cracked_1",
                                        "minecraft:underwater_ruin/cracked_2",
                                        "minecraft:underwater_ruin/cracked_3",
                                        "minecraft:underwater_ruin/cracked_4",
                                        "minecraft:underwater_ruin/cracked_5",
                                        "minecraft:underwater_ruin/cracked_6",
                                        "minecraft:underwater_ruin/cracked_7",
                                        "minecraft:underwater_ruin/cracked_8"),
                                4,
                                34,
                                List.of("minecraft:chests/underwater_ruin_small")),
                        "temple",
                        new PoseidonConfiguration.Wreck(
                                List.of(
                                        "minecraft:underwater_ruin/big_cracked_1",
                                        "minecraft:underwater_ruin/big_cracked_2",
                                        "minecraft:underwater_ruin/big_cracked_3",
                                        "minecraft:underwater_ruin/big_cracked_8"),
                                1,
                                48,
                                List.of("minecraft:chests/underwater_ruin_big"))));

        public static final Buried NONE = new Buried(0, Map.of());

        public Buried {
            groups = java.util.Collections.unmodifiableMap(new java.util.LinkedHashMap<>(groups));
            if (sink < 0 || sink > 16) {
                throw new IllegalArgumentException("a structure sinks 0 to 16 blocks: " + sink);
            }
        }
    }

    public record Vents(double chance, int reach, List<String> effects) {

        public static final Vents NONE = new Vents(0, 0, List.of());
        public static final Vents SHIPPED = new Vents(0.004, 3, List.of("nausea:0:6", "poison:1:3"));

        public Vents {
            effects = List.copyOf(effects);
            if (chance < 0 || chance > 1 || reach < 0 || reach > 8) {
                throw new IllegalArgumentException("a vent's chance is between 0 and 1 and its reach between 0 and 8");
            }
        }
    }

    public record SeaLife(
            int reach,
            boolean itemsDissolve,
            Duration itemsAfter,
            boolean creaturesBurn,
            double creatureDamage,
            List<String> spared) {

        public static final SeaLife SHIPPED = new SeaLife(
                32, true, Duration.ofSeconds(10), true, 2.0, List.of("drowned", "guardian", "elder_guardian"));

        public static final SeaLife NONE = new SeaLife(0, false, Duration.ofSeconds(10), false, 0, List.of());

        public SeaLife {
            Objects.requireNonNull(itemsAfter, "itemsAfter must not be null");
            spared = List.copyOf(spared);
            if (reach < 0 || reach > 64) {
                throw new IllegalArgumentException("the reach around a player is between 0 and 64 blocks");
            }
            if (itemsAfter.isNegative() || creatureDamage < 0) {
                throw new IllegalArgumentException("a wait and a damage are never below 0");
            }
        }
    }

    public record Armour(List<String> sets, boolean sea, boolean rain, int wear) {

        public static final Armour SHIPPED = new Armour(List.of("netherite"), true, true, 1);

        public static final Armour NONE = new Armour(List.of(), false, false, 0);

        public Armour {
            sets = sets.stream()
                    .map(set -> set.trim().toLowerCase(java.util.Locale.ROOT).replace("minecraft:", ""))
                    .filter(set -> !set.isEmpty())
                    .toList();
            if (wear < 0) {
                throw new IllegalArgumentException("wear is never below 0: " + wear);
            }
        }
    }

    public record CleanWater(double heals, List<String> effects) {

        public static final CleanWater SHIPPED = new CleanWater(4.0, List.of());

        public static final CleanWater NONE = new CleanWater(0, List.of());

        public CleanWater {
            effects = List.copyOf(effects);
            if (heals < 0 || heals > 1024) {
                throw new IllegalArgumentException("clean water heals from 0 to 1024: " + heals);
            }
        }
    }

    public record Look(String biome, String water, String waterFog, String fog, String sky) {

        public static final String SULFUR_SEA = "uxmskyblock:sulfur_sea";

        public static final Look SHIPPED = new Look(SULFUR_SEA, "#ffe66d", "#565f6b", "#fff3a8", "#e8ecf5");

        public Look {
            biome = biome.strip().toLowerCase(java.util.Locale.ROOT);
            water = colour("water", water);
            waterFog = colour("water-fog", waterFog);
            fog = colour("fog", fog);
            sky = colour("sky", sky);
            if (!biome.isEmpty() && org.bukkit.NamespacedKey.fromString(biome) == null) {
                throw new IllegalArgumentException("the biome \"" + biome + "\" is no key");
            }
        }

        private static String colour(String name, String written) {
            String colour = written.strip().toLowerCase(java.util.Locale.ROOT);
            if (!colour.matches("#[0-9a-f]{6}")) {
                throw new IllegalArgumentException(name + " is written #rrggbb, not \"" + written + "\"");
            }
            return colour;
        }

        public boolean paints() {
            return !biome.isEmpty();
        }
    }

    public record Tide(com.uxplima.uxmskyblock.core.domain.hazard.AcidTide tide, Duration checkEvery) {

        public static final Tide SHIPPED = new Tide(
                new com.uxplima.uxmskyblock.core.domain.hazard.AcidTide(2, Duration.ofMinutes(20)),
                Duration.ofSeconds(10));

        public static final Tide STILL =
                new Tide(com.uxplima.uxmskyblock.core.domain.hazard.AcidTide.STILL, Duration.ofSeconds(10));

        public Tide {
            Objects.requireNonNull(tide, "tide must not be null");
            Objects.requireNonNull(checkEvery, "checkEvery must not be null");
            if (checkEvery.toSeconds() < 1) {
                throw new IllegalArgumentException("the tide is looked at once a second at most: " + checkEvery);
            }
        }
    }

    public record Offering(List<String> items, int takes, String loot) {

        public Offering {
            items = items.stream()
                    .map(item -> item.strip().toLowerCase(java.util.Locale.ROOT))
                    .map(item -> item.contains(":") ? item : "minecraft:" + item)
                    .toList();
            loot = loot.strip();
            if (items.isEmpty() || loot.isEmpty() || takes < 1 || takes > 64) {
                throw new IllegalArgumentException("an offering names its items, takes 1 to 64 and names a loot table");
            }
        }

        public boolean takes(String key) {
            return items.contains(key);
        }
    }

    public record Offerings(Duration after, List<Offering> list) {

        public static final Offerings SHIPPED = new Offerings(
                Duration.ofSeconds(2),
                List.of(
                        new Offering(
                                List.of("minecraft:bone", "minecraft:rotten_flesh", "minecraft:spider_eye"),
                                8,
                                "minecraft:chests/underwater_ruin_small"),
                        new Offering(List.of("minecraft:gold_ingot"), 1, "minecraft:chests/buried_treasure"),
                        new Offering(
                                List.of("minecraft:diamond", "minecraft:emerald"),
                                1,
                                "minecraft:chests/underwater_ruin_big")));

        public static final Offerings NONE = new Offerings(Duration.ofSeconds(2), List.of());

        public Offerings {
            Objects.requireNonNull(after, "after must not be null");
            list = List.copyOf(list);
            if (after.isNegative()) {
                throw new IllegalArgumentException("an offering waits no less than nothing");
            }
        }

        public java.util.Optional<Offering> answering(String key) {
            return list.stream().filter(offering -> offering.takes(key)).findFirst();
        }
    }

    public record Between(boolean enabled, String world, int surface) {

        public static final Between SHIPPED = new Between(false, "", 98);

        public Between {
            world = world.strip();
            if (enabled && world.isEmpty()) {
                throw new IllegalArgumentException("a sea between islands names its world");
            }
        }

        public boolean runsThrough(String name) {
            return enabled && world.equals(name);
        }
    }

    public record Purification(boolean furnace, boolean brewingWithCoal) {}

    public AcidIslandConfiguration {
        Objects.requireNonNull(sea, "sea must not be null");
        Objects.requireNonNull(rules, "rules must not be null");
        Objects.requireNonNull(purification, "purification must not be null");
        Objects.requireNonNull(seaLife, "seaLife must not be null");
        Objects.requireNonNull(armour, "armour must not be null");
        Objects.requireNonNull(cleanWater, "cleanWater must not be null");
        Objects.requireNonNull(look, "look must not be null");
        Objects.requireNonNull(buried, "buried must not be null");
        Objects.requireNonNull(tide, "tide must not be null");
        Objects.requireNonNull(offerings, "offerings must not be null");
        Objects.requireNonNull(between, "between must not be null");
        waterProtection = List.copyOf(waterProtection);
        waterEffects = List.copyOf(waterEffects);
    }

    public static AcidIslandConfiguration defaultConfiguration() {
        return new AcidIslandConfiguration(
                true,
                Sea.SHIPPED,
                AcidRules.shipped(),
                List.of("water_breathing"),
                List.of("poison:0:3"),
                new Purification(true, true),
                SeaLife.SHIPPED,
                Armour.SHIPPED,
                CleanWater.SHIPPED,
                Look.SHIPPED,
                Buried.SHIPPED,
                Tide.SHIPPED,
                Offerings.SHIPPED,
                Between.SHIPPED);
    }

    public static Look look(ConfigurationNode node) {
        Look shipped = Look.SHIPPED;
        try {
            return new Look(
                    node.node("biome").getString(shipped.biome()),
                    node.node("water").getString(shipped.water()),
                    node.node("water-fog").getString(shipped.waterFog()),
                    node.node("fog").getString(shipped.fog()),
                    node.node("sky").getString(shipped.sky()));
        } catch (IllegalArgumentException e) {
            LOGGER.warning(() -> "modules/acidisland.conf sea look: " + e.getMessage() + ". The shipped look is used.");
            return shipped;
        }
    }

    public static AcidIslandConfiguration load(ConfigurationNode root) {
        return AcidIslandReader.load(root);
    }

    static Duration durationOf(String written, Duration fallback) {
        return AcidIslandValues.durationOf(written, fallback);
    }

    static List<String> strings(ConfigurationNode node, List<String> fallback) {
        return AcidIslandValues.strings(node, fallback);
    }
}
