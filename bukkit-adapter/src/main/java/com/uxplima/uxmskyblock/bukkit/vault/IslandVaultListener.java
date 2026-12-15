package com.uxplima.uxmskyblock.bukkit.vault;

import java.util.Objects;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;

public final class IslandVaultListener implements Listener {

    private final IslandVaultWindow window;

    public IslandVaultListener(IslandVaultWindow window) {
        this.window = Objects.requireNonNull(window, "window must not be null");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        Inventory inventory = event.getInventory();
        if (!(inventory.getHolder() instanceof IslandVaultWindow.VaultHolder holder)) {
            return;
        }
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (holder.takeTheWrite()) {
            window.commit(player, holder, holder.pageOf(inventory));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof IslandVaultWindow.VaultHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (holder.written().get()) {
            event.setCancelled(true);
            return;
        }
        int topSize = event.getView().getTopInventory().getSize();
        boolean out = takesOut(event, topSize);
        boolean in = putsIn(event, topSize);
        if ((out && !holder.mayWithdraw()) || (in && !holder.mayDeposit())) {
            event.setCancelled(true);
            window.sayTheRoleRefused(player, out && !holder.mayWithdraw());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof IslandVaultWindow.VaultHolder holder)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (holder.written().get()) {
            event.setCancelled(true);
            return;
        }
        if (holder.mayDeposit()) {
            return;
        }
        int topSize = event.getView().getTopInventory().getSize();
        boolean reachesThePage = event.getRawSlots().stream().anyMatch(slot -> slot < topSize);
        if (reachesThePage) {
            event.setCancelled(true);
            window.sayTheRoleRefused(player, false);
        }
    }

    private static boolean takesOut(InventoryClickEvent event, int topSize) {
        InventoryAction action = event.getAction();
        if (action == InventoryAction.COLLECT_TO_CURSOR) {
            return true;
        }
        if (!isOnThePage(event, topSize)) {
            return false;
        }
        return switch (action) {
            case PICKUP_ALL,
                    PICKUP_HALF,
                    PICKUP_ONE,
                    PICKUP_SOME,
                    MOVE_TO_OTHER_INVENTORY,
                    HOTBAR_SWAP,
                    HOTBAR_MOVE_AND_READD,
                    DROP_ONE_SLOT,
                    DROP_ALL_SLOT,
                    SWAP_WITH_CURSOR -> true;
            default -> false;
        };
    }

    private static boolean putsIn(InventoryClickEvent event, int topSize) {
        InventoryAction action = event.getAction();
        if (!isOnThePage(event, topSize)) {
            return action == InventoryAction.MOVE_TO_OTHER_INVENTORY;
        }
        return switch (action) {
            case PLACE_ALL, PLACE_ONE, PLACE_SOME, SWAP_WITH_CURSOR, HOTBAR_SWAP, HOTBAR_MOVE_AND_READD -> true;
            default -> false;
        };
    }

    private static boolean isOnThePage(InventoryClickEvent event, int topSize) {
        int raw = event.getRawSlot();
        return raw >= 0 && raw < topSize;
    }
}
