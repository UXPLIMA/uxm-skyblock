package com.uxplima.uxmskyblock.bukkit.config;

import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

public record OneBlockEntries(Map<String, Block> blocks, Map<String, Creature> creatures, Map<String, String> tables) {

    public static final OneBlockEntries NONE = new OneBlockEntries(Map.of(), Map.of());

    public OneBlockEntries {
        blocks = Map.copyOf(blocks);
        creatures = Map.copyOf(creatures);
        tables = Map.copyOf(tables);
    }

    public OneBlockEntries(Map<String, Block> blocks, Map<String, Creature> creatures) {
        this(blocks, creatures, Map.of());
    }

    public @Nullable String tableFor(String drawn, String phase) {
        Block entry = blocks.get(drawn);
        String table = entry != null && entry.loot() != null ? entry.loot() : tables.get(phase);
        return table == null || table.isBlank() ? null : table;
    }

    public record Block(
            String data,
            @Nullable String spawns,
            @Nullable String loot,
            @Nullable String rarity) {

        public Block {
            Objects.requireNonNull(data, "data");
        }

        public Block(String data, @Nullable String spawns) {
            this(data, spawns, null, null);
        }
    }

    public record Creature(String type, @Nullable String name, double scale, Map<String, String> equipment) {

        public Creature {
            Objects.requireNonNull(type, "type");
            equipment = Map.copyOf(equipment);
            if (scale < 0.0625 || scale > 16) {
                throw new IllegalArgumentException("a creature's scale is from 0.0625 to 16, not " + scale);
            }
        }
    }
}
