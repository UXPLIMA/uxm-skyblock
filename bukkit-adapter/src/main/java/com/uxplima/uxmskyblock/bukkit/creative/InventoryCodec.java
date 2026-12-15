package com.uxplima.uxmskyblock.bukkit.creative;

import org.bukkit.inventory.ItemStack;

public interface InventoryCodec {

    byte[] write(ItemStack[] items);

    ItemStack[] read(byte[] bytes);
}
