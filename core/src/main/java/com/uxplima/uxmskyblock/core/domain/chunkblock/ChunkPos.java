package com.uxplima.uxmskyblock.core.domain.chunkblock;

import java.util.List;

import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;

public record ChunkPos(int x, int z) {

    public static ChunkPos ofBlock(int blockX, int blockZ) {
        return new ChunkPos(blockX >> 4, blockZ >> 4);
    }

    public List<ChunkPos> neighbours() {
        return List.of(new ChunkPos(x + 1, z), new ChunkPos(x - 1, z), new ChunkPos(x, z + 1), new ChunkPos(x, z - 1));
    }

    public boolean touches(ChunkPos other) {
        return Math.abs(x - other.x) + Math.abs(z - other.z) == 1;
    }

    public boolean overlaps(IslandBounds bounds) {
        int minX = x << 4;
        int minZ = z << 4;
        return minX <= bounds.maxX()
                && minX + 15 >= bounds.minX()
                && minZ <= bounds.maxZ()
                && minZ + 15 >= bounds.minZ();
    }
}
