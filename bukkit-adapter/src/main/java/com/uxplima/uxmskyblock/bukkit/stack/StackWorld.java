package com.uxplima.uxmskyblock.bukkit.stack;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;

public interface StackWorld {

    void show(Block block, int size);

    void giveBack(Block block, Player breaker);
}
