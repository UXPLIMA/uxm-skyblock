package com.uxplima.uxmskyblock.bukkit.chunkblock;

import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkRequirement;

public interface ChunkPurse {

    long carried(Player player, ChunkRequirement line);

    long take(Player player, ChunkRequirement line, long wanted);

    void giveBack(Player player, ChunkRequirement line, long amount);

    static boolean handedIn(ChunkRequirement line) {
        return switch (line) {
            case ChunkRequirement.Money money -> money.from() == ChunkRequirement.Source.PLAYER;
            case ChunkRequirement.Currency currency -> currency.from() == ChunkRequirement.Source.PLAYER;
            case ChunkRequirement.Items items -> true;
            default -> false;
        };
    }
}
