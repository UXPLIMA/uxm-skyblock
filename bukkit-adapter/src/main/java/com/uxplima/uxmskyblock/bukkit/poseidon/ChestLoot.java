package com.uxplima.uxmskyblock.bukkit.poseidon;

import org.bukkit.block.Block;

@FunctionalInterface
public interface ChestLoot {

    void give(Block container, String lootTable, long seed);
}
