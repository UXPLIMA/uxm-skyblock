package com.uxplima.uxmskyblock.bukkit.vault;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import org.jspecify.annotations.Nullable;

final class WhatThePageOwes {

    static final int STORAGE_SLOTS = 36;

    record Moved(List<ItemStack> putIn, List<ItemStack> takenOut) {}

    private WhatThePageOwes() {}

    static List<ItemStack> openedWith(@Nullable ItemStack[] stored, int slots) {
        List<ItemStack> snapshot = new ArrayList<>(slots);
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = slot < stored.length ? stored[slot] : null;
            snapshot.add(stack == null ? new ItemStack(Material.AIR) : stack.clone());
        }
        return snapshot;
    }

    static List<ItemStack> beyond(@Nullable ItemStack[] stored, int slots) {
        int last = -1;
        for (int slot = slots; slot < stored.length; slot++) {
            ItemStack stack = stored[slot];
            if (stack != null && !stack.getType().isAir()) {
                last = slot;
            }
        }
        List<ItemStack> kept = new ArrayList<>();
        for (int slot = slots; slot <= last; slot++) {
            ItemStack stack = stored[slot];
            kept.add(stack == null ? new ItemStack(Material.AIR) : stack.clone());
        }
        return kept;
    }

    static Moved between(List<ItemStack> openedWith, @Nullable ItemStack[] window) {
        List<ItemStack> stillInThePage = new ArrayList<>();
        for (ItemStack stack : openedWith) {
            if (!stack.getType().isAir()) {
                stillInThePage.add(stack.clone());
            }
        }

        List<ItemStack> putIn = new ArrayList<>();
        for (ItemStack stack : window) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            ItemStack owed = stack.clone();
            for (Iterator<ItemStack> stored = stillInThePage.iterator(); stored.hasNext() && owed.getAmount() > 0; ) {
                ItemStack candidate = stored.next();
                if (!candidate.isSimilar(owed)) {
                    continue;
                }
                int settled = Math.min(candidate.getAmount(), owed.getAmount());
                owed.setAmount(owed.getAmount() - settled);
                candidate.setAmount(candidate.getAmount() - settled);
                if (candidate.getAmount() <= 0) {
                    stored.remove();
                }
            }
            if (owed.getAmount() > 0) {
                putIn.add(owed);
            }
        }
        return new Moved(List.copyOf(putIn), List.copyOf(stillInThePage));
    }

    static @Nullable ItemStack @Nullable [] asStored(
            @Nullable ItemStack[] inventory, @Nullable ItemStack cursor, Moved moved) {
        @Nullable ItemStack[] copy = new ItemStack[inventory.length];
        for (int slot = 0; slot < inventory.length; slot++) {
            ItemStack stack = inventory[slot];
            copy[slot] = stack == null || stack.getType().isAir() ? null : stack.clone();
        }
        int storage = Math.min(STORAGE_SLOTS, copy.length);
        if (cursor != null && !cursor.getType().isAir() && !add(copy, storage, cursor.clone())) {
            return null;
        }
        for (ItemStack takenOut : moved.takenOut()) {
            remove(copy, storage, takenOut.clone());
        }
        for (ItemStack putIn : moved.putIn()) {
            if (!add(copy, storage, putIn.clone())) {
                return null;
            }
        }
        return copy;
    }

    private static void remove(@Nullable ItemStack[] slots, int storage, ItemStack stack) {
        for (int slot = 0; slot < storage && stack.getAmount() > 0; slot++) {
            ItemStack held = slots[slot];
            if (held == null || !held.isSimilar(stack)) {
                continue;
            }
            int taken = Math.min(held.getAmount(), stack.getAmount());
            stack.setAmount(stack.getAmount() - taken);
            if (held.getAmount() == taken) {
                slots[slot] = null;
            } else {
                held.setAmount(held.getAmount() - taken);
            }
        }
    }

    private static boolean add(@Nullable ItemStack[] slots, int storage, ItemStack stack) {
        int max = Math.max(1, stack.getMaxStackSize());
        for (int slot = 0; slot < storage && stack.getAmount() > 0; slot++) {
            ItemStack held = slots[slot];
            if (held != null && held.isSimilar(stack) && held.getAmount() < max) {
                int moved = Math.min(max - held.getAmount(), stack.getAmount());
                held.setAmount(held.getAmount() + moved);
                stack.setAmount(stack.getAmount() - moved);
            }
        }
        for (int slot = 0; slot < storage && stack.getAmount() > 0; slot++) {
            if (slots[slot] == null) {
                ItemStack placed = stack.clone();
                placed.setAmount(Math.min(max, stack.getAmount()));
                slots[slot] = placed;
                stack.setAmount(stack.getAmount() - placed.getAmount());
            }
        }
        return stack.getAmount() <= 0;
    }
}
