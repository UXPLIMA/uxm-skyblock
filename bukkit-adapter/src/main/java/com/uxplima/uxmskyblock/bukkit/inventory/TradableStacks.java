package com.uxplima.uxmskyblock.bukkit.inventory;

import java.util.Objects;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class TradableStacks {

    private TradableStacks() {}

    public static boolean isPlain(ItemStack stack, Material material) {
        Objects.requireNonNull(material, "material must not be null");
        return stack.getType() == material && stack.isSimilar(new ItemStack(material));
    }

    public static int countOf(Player player, Material material) {
        int held = 0;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack != null && isPlain(stack, material)) {
                held += stack.getAmount();
            }
        }
        return held;
    }

    public static void take(Player player, Material material, int amount) {
        int remaining = amount;
        for (int slot = 0; slot < player.getInventory().getSize() && remaining > 0; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack == null || !isPlain(stack, material)) {
                continue;
            }
            int taken = Math.min(stack.getAmount(), remaining);
            remaining -= taken;
            if (taken >= stack.getAmount()) {
                player.getInventory().setItem(slot, null);
            } else {
                stack.setAmount(stack.getAmount() - taken);
                player.getInventory().setItem(slot, stack);
            }
        }
    }

    public static void give(Player player, Material material, int amount) {
        int remaining = amount;
        while (remaining > 0) {
            int stackSize = Math.min(remaining, material.getMaxStackSize());
            for (ItemStack overflow : player.getInventory()
                    .addItem(new ItemStack(material, stackSize))
                    .values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), overflow);
            }
            remaining -= stackSize;
        }
    }
}
