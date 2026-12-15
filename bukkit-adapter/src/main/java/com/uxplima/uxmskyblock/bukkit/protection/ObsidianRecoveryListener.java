package com.uxplima.uxmskyblock.bukkit.protection;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import com.uxplima.uxmskyblock.bukkit.config.ProtectionConfiguration;

public final class ObsidianRecoveryListener implements Listener {

    private volatile com.uxplima.uxmskyblock.bukkit.effect.@org.jspecify.annotations.Nullable InteractionEffects
            effects;

    private volatile com.uxplima.uxmskyblock.bukkit.effect.@org.jspecify.annotations.Nullable InteractionEffectPlayer
            effectPlayer;

    public void useEffects(
            com.uxplima.uxmskyblock.bukkit.effect.@org.jspecify.annotations.Nullable InteractionEffects effects,
            com.uxplima.uxmskyblock.bukkit.effect.@org.jspecify.annotations.Nullable InteractionEffectPlayer player) {
        this.effects = effects;
        this.effectPlayer = player;
    }

    private final ProtectionConfiguration config;
    private final Clock clock;
    private final Map<FormedAt, Instant> accidentalObsidian = new ConcurrentHashMap<>();

    private record FormedAt(UUID world, int x, int y, int z) {
        static FormedAt of(Block block) {
            return new FormedAt(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        }
    }

    public ObsidianRecoveryListener(ProtectionConfiguration config) {
        this(config, Clock.systemUTC());
    }

    public ObsidianRecoveryListener(ProtectionConfiguration config, Clock clock) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockForm(BlockFormEvent event) {
        if (!config.obsidianRecoveryEnabled()) {
            return;
        }

        if (!config.obsidianRecoveryAccidentalOnly()) {
            return;
        }
        if (event.getNewState().getType() == Material.OBSIDIAN) {
            Instant now = Instant.now(clock);
            accidentalObsidian.values().removeIf(formedAt -> hasExpired(formedAt, now));
            accidentalObsidian.put(FormedAt.of(event.getBlock()), now);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (!config.obsidianRecoveryEnabled()) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Block clickedBlock = event.getClickedBlock();
        if (clickedBlock == null || clickedBlock.getType() != Material.OBSIDIAN) {
            return;
        }
        ItemStack item = event.getItem();
        if (item == null || item.getType() != Material.BUCKET) {
            return;
        }

        Location loc = clickedBlock.getLocation();
        FormedAt key = FormedAt.of(clickedBlock);
        Instant formedAt = accidentalObsidian.get(key);

        if (config.obsidianRecoveryAccidentalOnly()) {
            if (formedAt == null) {
                return;
            }
            if (hasExpired(formedAt, Instant.now(clock))) {
                accidentalObsidian.remove(key);
                return;
            }
        }

        event.setCancelled(true);
        accidentalObsidian.remove(key);
        clickedBlock.setType(Material.AIR);

        Player player = event.getPlayer();
        updateBucket(player, item);

        if (loc.getWorld() != null) {
            com.uxplima.uxmskyblock.bukkit.effect.InteractionEffects written = this.effects;
            com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer plays = this.effectPlayer;
            if (written != null && plays != null) {
                plays.fire(written, "obsidian-recovery", player);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (event.getBlock().getType() == Material.OBSIDIAN) {
            accidentalObsidian.remove(FormedAt.of(event.getBlock()));
        }
    }

    private void updateBucket(Player player, ItemStack bucketItem) {
        if (bucketItem.getAmount() == 1) {
            player.getInventory().setItemInMainHand(new ItemStack(Material.LAVA_BUCKET));
        } else {
            bucketItem.setAmount(bucketItem.getAmount() - 1);
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(new ItemStack(Material.LAVA_BUCKET));
            if (!overflow.isEmpty() && player.getWorld() != null) {
                for (ItemStack dropped : overflow.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), dropped);
                }
            }
        }
    }

    private boolean hasExpired(Instant formedAt, Instant now) {
        return now.isAfter(formedAt.plus(config.obsidianRecoveryExpiration()));
    }

    int remembered() {
        return accidentalObsidian.size();
    }
}
