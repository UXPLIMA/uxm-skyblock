package com.uxplima.uxmskyblock.bukkit.creative;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import org.jspecify.annotations.Nullable;

public final class SealedInventory {

    private static final Logger LOGGER = Logger.getLogger(SealedInventory.class.getName());
    private static final Map<UUID, Kept> KEPT = new ConcurrentHashMap<>();

    @SuppressWarnings("ArrayRecordComponent")
    public record Kept(
            String owner,
            byte[] written,
            ItemStack[] items,
            GameMode mode,
            int level,
            float exp,
            List<PotionEffect> effects,
            boolean flight) {

        public Kept {
            Objects.requireNonNull(owner, "owner");
            Objects.requireNonNull(mode, "mode");
            written = written.clone();
            items = copy(items);
            effects = List.copyOf(effects);
        }

        @Override
        public byte[] written() {
            return written.clone();
        }

        @Override
        public ItemStack[] items() {
            return copy(items);
        }

        private static ItemStack[] copy(@Nullable ItemStack[] items) {
            ItemStack[] copy = new ItemStack[items.length];
            for (int slot = 0; slot < items.length; slot++) {
                ItemStack item = items[slot];
                copy[slot] = item == null ? null : item.clone();
            }
            return copy;
        }
    }

    private final InventoryCodec codec;
    private final String owner;
    private final Predicate<Player> inPlay;

    public SealedInventory(InventoryCodec codec, String owner) {
        this(codec, owner, player -> true);
    }

    public SealedInventory(InventoryCodec codec, String owner, Predicate<Player> inPlay) {
        this.codec = Objects.requireNonNull(codec, "codec must not be null");
        this.owner = Objects.requireNonNull(owner, "owner must not be null");
        this.inPlay = Objects.requireNonNull(inPlay, "inPlay must not be null");
    }

    public static boolean lift(Player player, InventoryCodec codec) {
        Kept kept = KEPT.get(player.getUniqueId());
        return kept != null && new SealedInventory(codec, kept.owner()).unseal(player);
    }

    public static @Nullable Kept keptFor(Player player) {
        return KEPT.get(player.getUniqueId());
    }

    public static void forget(Player player) {
        KEPT.remove(player.getUniqueId());
    }

    public boolean isSealed(Player player) {
        return holds(player);
    }

    public static boolean holds(Player player) {
        return KEPT.containsKey(player.getUniqueId());
    }

    public boolean seal(Player player) {
        if (isSealed(player) || !inPlay.test(player)) {
            return false;
        }
        player.closeInventory();
        ItemStack[] items = player.getInventory().getContents();
        KEPT.put(
                player.getUniqueId(),
                new Kept(
                        owner,
                        codec.write(items),
                        items,
                        player.getGameMode(),
                        player.getLevel(),
                        player.getExp(),
                        List.copyOf(player.getActivePotionEffects()),
                        player.getAllowFlight()));
        player.getInventory().clear();
        return true;
    }

    public boolean unseal(Player player) {
        Kept kept = KEPT.get(player.getUniqueId());
        if (kept == null || !owner.equals(kept.owner())) {
            return false;
        }
        player.closeInventory();
        player.setGameMode(kept.mode());
        player.getInventory().clear();
        try {
            player.getInventory().setContents(codec.read(kept.written()));
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, e, () -> "The items kept for " + player.getName() + " could not be read.");
            return false;
        }
        player.setLevel(kept.level());
        player.setExp(kept.exp());
        for (PotionEffect effect : List.copyOf(player.getActivePotionEffects())) {
            player.removePotionEffect(effect.getType());
        }
        for (PotionEffect effect : kept.effects()) {
            player.addPotionEffect(effect);
        }
        KEPT.remove(player.getUniqueId());
        return true;
    }

    public static String effectLine(PotionEffect effect) {
        return effect.getType().getKey().asString() + " " + effect.getAmplifier() + " " + effect.getDuration() + " "
                + effect.isAmbient() + " " + effect.hasParticles() + " " + effect.hasIcon();
    }

    public static @org.jspecify.annotations.Nullable PotionEffect effectWritten(String written) {
        String[] parts = written.split(" ", -1);
        if (parts.length != 6) {
            return null;
        }
        PotionEffectType type = com.uxplima.uxmskyblock.bukkit.effect.PotionEffectLines.named(parts[0]);
        if (type == null) {
            return null;
        }
        try {
            return new PotionEffect(
                    type,
                    Integer.parseInt(parts[2]),
                    Integer.parseInt(parts[1]),
                    Boolean.parseBoolean(parts[3]),
                    Boolean.parseBoolean(parts[4]),
                    Boolean.parseBoolean(parts[5]));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
