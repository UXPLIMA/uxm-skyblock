package com.uxplima.uxmskyblock.bukkit.stack;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

public final class BlockStacks {

    private static final String NAMESPACE = "uxmskyblock";
    private static final String PREFIX = "stack_";

    private BlockStacks() {}

    public record Place(int x, int y, int z) {}

    public static int size(Block block) {
        Objects.requireNonNull(block, "block must not be null");
        Integer written = block.getChunk().getPersistentDataContainer().get(keyOf(block), PersistentDataType.INTEGER);
        return written == null || written < 1 ? 1 : written;
    }

    public static void set(Block block, int size) {
        Objects.requireNonNull(block, "block must not be null");
        PersistentDataContainer data = block.getChunk().getPersistentDataContainer();
        if (size <= 1) {
            data.remove(keyOf(block));
        } else {
            data.set(keyOf(block), PersistentDataType.INTEGER, size);
        }
    }

    public static Map<Place, Integer> in(Chunk chunk) {
        Objects.requireNonNull(chunk, "chunk must not be null");
        PersistentDataContainer data = chunk.getPersistentDataContainer();
        Map<Place, Integer> stacks = new HashMap<>();
        for (NamespacedKey key : data.getKeys()) {
            if (!NAMESPACE.equals(key.getNamespace()) || !key.getKey().startsWith(PREFIX)) {
                continue;
            }
            String[] at = key.getKey().substring(PREFIX.length()).split("_", -1);
            Integer size = data.get(key, PersistentDataType.INTEGER);
            if (at.length != 3 || size == null || size < 2) {
                continue;
            }
            try {
                int x = (chunk.getX() << 4) + Integer.parseInt(at[0]);
                int y = Integer.parseInt(at[1]);
                int z = (chunk.getZ() << 4) + Integer.parseInt(at[2]);
                stacks.put(new Place(x, y, z), size);
            } catch (NumberFormatException unreadable) {
                // ignored
            }
        }
        return stacks;
    }

    static NamespacedKey keyOf(Block block) {
        return new NamespacedKey(
                NAMESPACE, PREFIX + (block.getX() & 15) + "_" + block.getY() + "_" + (block.getZ() & 15));
    }
}
