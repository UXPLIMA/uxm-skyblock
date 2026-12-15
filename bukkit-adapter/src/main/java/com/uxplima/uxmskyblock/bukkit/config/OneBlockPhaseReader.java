package com.uxplima.uxmskyblock.bukkit.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;

import com.uxplima.uxmskyblock.bukkit.outside.OutsideContent;
import com.uxplima.uxmskyblock.core.domain.requirement.Requirement;
import com.uxplima.uxmskyblock.core.domain.requirement.RequirementLines;
import org.spongepowered.configurate.ConfigurationNode;

final class OneBlockPhaseReader {

    private OneBlockPhaseReader() {}

    static Map<String, Double> blocks(
            String phase, ConfigurationNode node, Map<String, OneBlockEntries.Block> entries) {
        Map<String, Double> weights = new LinkedHashMap<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> entry :
                node.childrenMap().entrySet()) {
            String written = String.valueOf(entry.getKey());
            ConfigurationNode value = entry.getValue();
            if (value.isMap()) {
                String data = value.node("block").getString(written);
                String spawns = value.node("spawns").getString();
                String known = blockData(data);
                if (known == null || (spawns != null && OneBlockConfiguration.creatureName(spawns) == null)) {
                    OneBlockConfiguration.warn(
                            () -> "OneBlock phase '" + phase + "' has the entry '" + written + "', whose block '"
                                    + data + "'" + (spawns == null ? "" : " or creature '" + spawns + "'")
                                    + " the server does not know, and it is left out.");
                    continue;
                }
                String drawn = phase + "/" + written;
                entries.put(
                        drawn,
                        new OneBlockEntries.Block(
                                known,
                                spawns == null ? null : OneBlockConfiguration.creatureName(spawns),
                                value.node("loot").getString(),
                                value.node("rarity").getString()));
                weights.merge(drawn, value.node("weight").getDouble(1), Double::sum);
                continue;
            }
            if (outside(phase, written, OutsideContent.Kind.BLOCK, value, weights)) {
                continue;
            }
            String known = blockData(written);
            if (known == null) {
                OneBlockConfiguration.warn(() -> "OneBlock phase '" + phase + "' names '" + written
                        + "', which is not a block, and it is left out.");
                continue;
            }
            weights.merge(known, value.getDouble(0), Double::sum);
        }
        return weights;
    }

    static Map<String, Double> creatures(
            String phase, ConfigurationNode node, Map<String, OneBlockEntries.Creature> entries) {
        Map<String, Double> weights = new LinkedHashMap<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> entry :
                node.childrenMap().entrySet()) {
            String written = String.valueOf(entry.getKey());
            ConfigurationNode value = entry.getValue();
            if (value.isMap()) {
                OneBlockEntries.Creature creature = creature(phase, written, value);
                if (creature == null) {
                    continue;
                }
                String drawn = phase + "/" + written;
                entries.put(drawn, creature);
                weights.merge(drawn, value.node("weight").getDouble(1), Double::sum);
                continue;
            }
            if (outside(phase, written, OutsideContent.Kind.CREATURE, value, weights)) {
                continue;
            }
            String known = OneBlockConfiguration.creatureName(written);
            if (known == null) {
                OneBlockConfiguration.warn(() -> "OneBlock phase '" + phase + "' names '" + written
                        + "', which is not a creature that can be spawned, and it is left out.");
                continue;
            }
            weights.merge(known, value.getDouble(0), Double::sum);
        }
        return weights;
    }

    static OneBlockEntries.@org.jspecify.annotations.Nullable Creature creature(
            String phase, String written, ConfigurationNode value) {
        String type = OneBlockConfiguration.creatureName(value.node("type").getString(written));
        if (type == null) {
            OneBlockConfiguration.warn(
                    () -> "OneBlock phase '" + phase + "' has the creature '" + written + "', whose type '"
                            + value.node("type").getString(written) + "' cannot be spawned, and it is left out.");
            return null;
        }
        Map<String, String> equipment = new LinkedHashMap<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> worn :
                value.node("equipment").childrenMap().entrySet()) {
            String slot = String.valueOf(worn.getKey()).toLowerCase(Locale.ROOT);
            Material item = Material.matchMaterial(worn.getValue().getString(""));
            if (!OneBlockConfiguration.SLOTS.contains(slot) || item == null || item.isAir()) {
                OneBlockConfiguration.warn(() -> "OneBlock phase '" + phase + "', creature '" + written + "': '"
                        + worn.getKey()
                        + " = " + worn.getValue().getString("") + "' is no slot of " + OneBlockConfiguration.SLOTS
                        + " with an item the server knows, and it is left out.");
                continue;
            }
            equipment.put(slot, item.name());
        }
        try {
            return new OneBlockEntries.Creature(
                    type, value.node("name").getString(), value.node("scale").getDouble(1), equipment);
        } catch (IllegalArgumentException wrong) {
            OneBlockConfiguration.warn(() -> "OneBlock phase '" + phase + "', creature '" + written + "': "
                    + wrong.getMessage() + ". It is left out.");
            return null;
        }
    }

    static @org.jspecify.annotations.Nullable OneBlockBiome biome(String phase, String written, String area) {
        if (written.isBlank()) {
            return null;
        }
        NamespacedKey key = NamespacedKey.fromString(written.strip().toLowerCase(Locale.ROOT));
        org.bukkit.block.Biome biome = key == null
                ? null
                : io.papermc.paper.registry.RegistryAccess.registryAccess()
                        .getRegistry(io.papermc.paper.registry.RegistryKey.BIOME)
                        .get(key);
        if (biome == null) {
            OneBlockConfiguration.warn(() -> "OneBlock phase '" + phase + "' names the biome '" + written
                    + "', which the server does not know, so the phase leaves the biome as it is.");
            return null;
        }
        String around = area.strip().toLowerCase(Locale.ROOT);
        if (around.isEmpty() || around.equals("island")) {
            return new OneBlockBiome(biome, OneBlockBiome.ISLAND);
        }
        try {
            int radius = Integer.parseInt(around);
            if (radius >= 0) {
                return new OneBlockBiome(biome, radius);
            }
        } catch (NumberFormatException notANumber) {
            // ignored
        }
        OneBlockConfiguration.warn(() -> "OneBlock phase '" + phase + "' has biome-area '" + area
                + "', which is neither island nor a number of blocks, so the whole island takes the biome.");
        return new OneBlockBiome(biome, OneBlockBiome.ISLAND);
    }

    static boolean outside(
            String phase,
            String written,
            OutsideContent.Kind kind,
            ConfigurationNode value,
            Map<String, Double> weights) {
        OutsideContent.Named named = OutsideContent.named(written, kind).orElse(null);
        if (named == null) {
            return false;
        }
        if (named.present()) {
            weights.merge(named.written(), value.getDouble(0), Double::sum);
        } else {
            OneBlockConfiguration.warn(() -> "OneBlock phase '" + phase + "' names '" + written + "', and "
                    + named.plugin() + " is not on this server, so it is left out.");
        }
        return true;
    }

    static @org.jspecify.annotations.Nullable String blockData(String written) {
        int states = written.indexOf('[');
        String base = blockName(states < 0 ? written : written.substring(0, states));
        if (base == null || states < 0) {
            return base;
        }
        try {
            return org.bukkit.Bukkit.createBlockData(written.toLowerCase(Locale.ROOT))
                    .getAsString();
        } catch (IllegalArgumentException wrong) {
            return null;
        }
    }

    static @org.jspecify.annotations.Nullable String blockName(String written) {
        Material material = Material.matchMaterial(written);
        return material != null && material.isBlock() && !material.isAir() ? material.name() : null;
    }

    static @org.jspecify.annotations.Nullable String drawableCreature(String written) {
        var named = OutsideContent.named(written, OutsideContent.Kind.CREATURE);
        if (named.isPresent()) {
            return named.get().present() ? named.get().written() : null;
        }
        return OneBlockConfiguration.creatureName(written);
    }

    static @org.jspecify.annotations.Nullable String drawableBlock(String written) {
        var named = OutsideContent.named(written, OutsideContent.Kind.BLOCK);
        if (named.isPresent()) {
            return named.get().present() ? named.get().written() : null;
        }
        return blockData(written);
    }

    static String icon(String phase, String written) {
        Material material = Material.matchMaterial(written);
        if (material == null || material.isAir()) {
            OneBlockConfiguration.warn(() -> "OneBlock phase '" + phase + "' has the icon '" + written
                    + "', which the server does not know, so " + OneBlockConfiguration.DEFAULT_ICON + " is used.");
            return OneBlockConfiguration.DEFAULT_ICON;
        }
        return material.name();
    }

    static OneBlockGate gate(String phase, ConfigurationNode node) {
        Duration wait = Duration.ZERO;
        String written = node.node("wait").getString("").strip();
        if (!written.isEmpty()) {
            Optional<Duration> read = RequirementLines.duration(written);
            if (read.isPresent()) {
                wait = read.get();
            } else {
                OneBlockConfiguration.warn(() -> "OneBlock phase '" + phase + "' waits '" + written
                        + "', which is no time such as 5m or 1h30m, so it waits for nothing.");
            }
        }
        List<Requirement> requires = new ArrayList<>();
        for (ConfigurationNode line : node.node("requires").childrenList()) {
            String text = line.getString("");
            Optional<Requirement> read = RequirementLines.parse(text);
            if (read.isEmpty()
                    || read.get() instanceof Requirement.Wait
                    || read.get() instanceof Requirement.Points
                    || (read.get() instanceof Requirement.Level level && level.level() == Requirement.Level.LADDER)) {
                OneBlockConfiguration.warn(() -> "OneBlock phase '" + phase + "' requires '" + text
                        + "', which it cannot ask, and the line is left out. A wait is written as wait = \"5m\".");
                continue;
            }
            requires.add(read.get());
        }
        return new OneBlockGate(wait, requires);
    }

    static OneBlockDisplay display(ConfigurationNode node) {
        OneBlockDisplay shipped = OneBlockDisplay.SHIPPED;
        String bar = node.node("bar").getString(shipped.bar().key());
        OneBlockDisplay.Bar shown = OneBlockDisplay.Bar.named(bar).orElseGet(() -> {
            OneBlockConfiguration.warn(
                    () -> "progress.bar is '" + bar + "', which is none of bossbar, actionbar and none, so "
                            + shipped.bar().key() + " is used.");
            return shipped.bar();
        });
        String linger = node.node("linger").getString("").strip();
        Duration stays = linger.isEmpty()
                ? shipped.linger()
                : RequirementLines.duration(linger)
                        .filter(time -> !time.isZero())
                        .orElseGet(() -> {
                            OneBlockConfiguration.warn(
                                    () -> "progress.linger is '" + linger + "', which is no time, so "
                                            + shipped.linger().toSeconds() + " seconds is used.");
                            return shipped.linger();
                        });
        return new OneBlockDisplay(shown, stays, node.node("line").getBoolean(shipped.line()));
    }

    static Map<String, OneBlockLists> lists(String phase, ConfigurationNode node) {
        Map<String, OneBlockLists> byEvent = new LinkedHashMap<>();
        for (String event : OneBlockLists.EVENTS) {
            ConfigurationNode written = node.node(event);
            if (written.virtual()) {
                continue;
            }
            try {
                byEvent.put(
                        event,
                        new OneBlockLists(
                                EffectsConfiguration.parseAll(
                                        "oneblock phase " + phase + ", " + event + ".breaker",
                                        written.node("breaker").getList(String.class, List.of())),
                                EffectsConfiguration.parseAll(
                                        "oneblock phase " + phase + ", " + event + ".members",
                                        written.node("members").getList(String.class, List.of())),
                                event.equals(OneBlockLists.LUCKY) ? chance(phase, written.node("chance")) : 1));
            } catch (org.spongepowered.configurate.serialize.SerializationException wrong) {
                OneBlockConfiguration.warn(() -> "OneBlock phase '" + phase + "', " + event + " cannot be read: "
                        + wrong.getMessage() + ". The shipped list in modules/effects.conf runs instead.");
            }
        }
        return byEvent;
    }

    static double chance(String phase, ConfigurationNode node) {
        double chance = node.getDouble(-1);
        if (chance >= 0 && chance <= 1) {
            return chance;
        }
        OneBlockConfiguration.warn(() -> "OneBlock phase '" + phase + "' has a lucky break with chance '" + node.raw()
                + "', which is no chance from 0 to 1, so no break of it is lucky.");
        return 0;
    }
}
