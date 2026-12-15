package com.uxplima.uxmskyblock.bukkit.listener;

import org.bukkit.Location;
import org.bukkit.event.inventory.InventoryType;

import org.jspecify.annotations.Nullable;

final class ContainerPlaces {

    private ContainerPlaces() {}

    static boolean standsThere(InventoryType type, org.bukkit.block.Block block) {
        org.bukkit.Material material = block.getType();
        return switch (type) {
            case ANVIL -> org.bukkit.Tag.ANVIL.isTagged(material);
            case SMITHING -> material == org.bukkit.Material.SMITHING_TABLE;
            case BEACON -> material == org.bukkit.Material.BEACON;
            default -> block.getState() instanceof org.bukkit.inventory.InventoryHolder;
        };
    }

    static @Nullable Location blockLocationOf(org.bukkit.inventory.Inventory inventory) {
        return switch (inventory.getHolder()) {
            case org.bukkit.inventory.BlockInventoryHolder block ->
                block.getBlock().getLocation();
            case org.bukkit.block.DoubleChest chest -> chest.getLocation();
            case null, default -> null;
        };
    }
}
