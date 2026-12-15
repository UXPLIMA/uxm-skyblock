package com.uxplima.uxmskyblock.bukkit.chunkblock;

import java.util.function.Consumer;
import java.util.function.Function;

import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;

import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkPos;

public interface SignPainter {

    void draw(
            World world,
            String owner,
            ChunkPos chunk,
            ChunkSigns.Spot spot,
            Function<Player, Component> text,
            Consumer<Player> clicked);

    int clear(Chunk chunk, String owner);

    int unloaded(Chunk chunk);
}
