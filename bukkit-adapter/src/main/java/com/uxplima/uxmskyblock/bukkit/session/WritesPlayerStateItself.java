package com.uxplima.uxmskyblock.bukkit.session;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import org.jspecify.annotations.Nullable;

public interface WritesPlayerStateItself {

    default ItemStack @Nullable [] inventoryAsStored(Player player, Inventory window) {
        return null;
    }

    static java.util.Optional<WritesPlayerStateItself> of(@Nullable Inventory top) {
        if (top == null) {
            return java.util.Optional.empty();
        }
        if (top.getHolder() instanceof WritesPlayerStateItself window) {
            return java.util.Optional.of(window);
        }
        if (top.getHolder() instanceof com.uxplima.uxmlib.menu.runtime.MenuHolder menu
                && menu.ctx().subjectRaw().orElse(null) instanceof WritesPlayerStateItself window) {
            return java.util.Optional.of(window);
        }
        return java.util.Optional.empty();
    }
}
