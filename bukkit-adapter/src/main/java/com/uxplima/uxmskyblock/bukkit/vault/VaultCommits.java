package com.uxplima.uxmskyblock.bukkit.vault;

import java.util.List;
import java.util.Objects;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import com.uxplima.uxmskyblock.bukkit.inventory.BukkitInventorySerializer;
import com.uxplima.uxmskyblock.bukkit.session.ActiveSession;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.inventory.PlayerStateWrite;
import com.uxplima.uxmskyblock.core.domain.vault.VaultAuditLogEntry;
import org.jspecify.annotations.Nullable;

final class VaultCommits {

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(VaultCommits.class.getName());

    private final IslandVaultWindow host;

    VaultCommits(IslandVaultWindow host) {
        this.host = host;
    }

    public void commit(Player player, IslandVaultWindow.VaultHolder holder, ItemStack[] contents) {
        Objects.requireNonNull(holder, "holder must not be null");
        byte[] serialized = BukkitInventorySerializer.serializeItemStacks(holder.stored(contents));
        List<VaultAuditLogEntry> auditTrail = VaultAuditTrail.of(holder, contents);
        IslandVaultWindow.PlayerAtClose playerState = host.stateOf(player, holder);
        if (playerState != null) {
            playerState.session().selfWriteBegun();
        }
        host.schedulerPort.async(() -> {
            try {
                commitPage(holder, serialized, playerState, auditTrail);
                IslandVaultWindow.landed(playerState);
            } catch (RuntimeException e) {
                host.schedulerPort.onEntity(new PlayerUuid(player.getUniqueId()), () -> {
                    try {
                        host.messages.send(player, "vault.commit_refused");
                        settleTheRefusedCommit(player, holder, contents);
                    } finally {
                        IslandVaultWindow.landed(playerState);
                    }
                });
            }
        });
    }

    void commitPage(
            IslandVaultWindow.VaultHolder holder,
            byte[] serialized,
            IslandVaultWindow.@Nullable PlayerAtClose player,
            List<VaultAuditLogEntry> auditTrail) {
        com.uxplima.uxmskyblock.core.domain.vault.VaultSessionId sessionId =
                com.uxplima.uxmskyblock.core.domain.vault.VaultSessionId.fromString(holder.sessionId());
        if (player == null) {
            host.vaultService.commitVaultPage(
                    sessionId, serialized, holder.profileId().toString(), null, auditTrail);
            return;
        }
        ActiveSession session = player.session();
        session.writes().lock();
        try {
            long version = session.lastDurableVersion();
            PlayerStateWrite write = new PlayerStateWrite(
                    session.playerUuid(),
                    player.node(),
                    session.sessionEpoch(),
                    version,
                    player.state().withInventoryNbt(version, player.state().inventoryNbt()));
            host.vaultService.commitVaultPage(
                    sessionId, serialized, holder.profileId().toString(), write, auditTrail);
            session.setLastDurableVersion(write.writtenVersion());
        } finally {
            session.writes().unlock();
        }
    }

    public void writeBeforeStop(Player player) {
        org.bukkit.inventory.Inventory top = player.getOpenInventory().getTopInventory();
        IslandVaultWindow.VaultHolder holder =
                IslandVaultWindow.VaultHolder.of(top).orElse(null);
        if (top == null || holder == null || !holder.takeTheWrite()) {
            return;
        }
        @Nullable ItemStack[] contents = holder.pageOf(top);
        IslandVaultWindow.PlayerAtClose playerState = host.stateOf(player, holder);
        try {
            commitPage(
                    holder,
                    BukkitInventorySerializer.serializeItemStacks(holder.stored(contents)),
                    playerState,
                    VaultAuditTrail.of(holder, contents));
        } catch (RuntimeException e) {
            LOGGER.log(
                    java.util.logging.Level.WARNING,
                    "The vault page open for " + player.getName()
                            + " could not be written at a stop; the player is put back as the page stands",
                    e);
            settleTheRefusedCommit(player, holder, contents);
        }
    }

    void closeBeforeTheLeaseRunsOut(Player player, IslandVaultWindow.VaultHolder holder) {
        java.time.Duration lease = host.configuration.leaseDuration();
        java.time.Duration closeAt = lease.multipliedBy(5).dividedBy(6);
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());
        host.schedulerPort.asyncAfter(
                closeAt,
                () -> host.schedulerPort.onEntity(playerUuid, () -> {
                    if (player.isOnline()
                            && IslandVaultWindow.VaultHolder.of(
                                                    player.getOpenInventory().getTopInventory())
                                            .orElse(null)
                                    == holder) {
                        host.messages.send(player, "vault.closed_to_save");
                        player.closeInventory();
                    }
                }));
    }

    void settleTheRefusedCommit(Player player, IslandVaultWindow.VaultHolder holder, ItemStack[] atClose) {
        WhatThePageOwes.Moved moved = WhatThePageOwes.between(holder.openedWith(), atClose);
        List<ItemStack> stillInThePage = moved.takenOut();
        List<ItemStack> putIn = moved.putIn();

        for (ItemStack takenOut : stillInThePage) {
            for (ItemStack kept : player.getInventory().removeItem(takenOut).values()) {
                LOGGER.warning(() -> player.getName() + " took " + kept.getAmount() + " " + kept.getType()
                        + " out of vault page " + holder.page() + " of island " + holder.islandId()
                        + " under a refused save and no longer holds them. The page still holds them.");
            }
        }
        for (ItemStack owed : putIn) {
            for (ItemStack overflow : player.getInventory().addItem(owed).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), overflow);
            }
        }
    }
}
