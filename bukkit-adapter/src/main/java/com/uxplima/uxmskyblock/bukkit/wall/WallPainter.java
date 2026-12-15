package com.uxplima.uxmskyblock.bukkit.wall;

import org.bukkit.Chunk;
import org.bukkit.World;

import com.uxplima.uxmskyblock.core.domain.wall.WallSegment;

public interface WallPainter {

    void draw(World world, String owner, WallSegment wall, WallStyle style);

    int clear(Chunk chunk, String owner);
}
