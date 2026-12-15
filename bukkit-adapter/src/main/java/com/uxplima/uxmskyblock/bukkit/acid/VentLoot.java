package com.uxplima.uxmskyblock.bukkit.acid;

import java.util.List;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

@FunctionalInterface
public interface VentLoot {

    List<ItemStack> roll(String table, Location at, Player player);
}
