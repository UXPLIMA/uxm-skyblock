package com.uxplima.uxmskyblock.bukkit.mission;

import org.bukkit.inventory.ItemStack;

import org.jspecify.annotations.Nullable;

final class CraftCount {

    private CraftCount() {}

    static long made(ItemStack result, @Nullable ItemStack[] grid, boolean shiftClick, @Nullable ItemStack[] storage) {
        if (result.getType().isAir() || result.getAmount() <= 0) {
            return 0;
        }
        if (!shiftClick) {
            return result.getAmount();
        }
        int times = Integer.MAX_VALUE;
        for (ItemStack ingredient : grid) {
            if (ingredient != null && !ingredient.getType().isAir()) {
                times = Math.min(times, ingredient.getAmount());
            }
        }
        if (times == Integer.MAX_VALUE) {
            return 0;
        }
        long room = 0;
        int most = result.getMaxStackSize();
        for (ItemStack slot : storage) {
            if (slot == null || slot.getType().isAir()) {
                room += most;
            } else if (slot.isSimilar(result)) {
                room += Math.max(0, most - slot.getAmount());
            }
        }
        long wanted = (long) times * result.getAmount();
        long fits = room / result.getAmount() * result.getAmount();
        return Math.min(wanted, fits);
    }
}
