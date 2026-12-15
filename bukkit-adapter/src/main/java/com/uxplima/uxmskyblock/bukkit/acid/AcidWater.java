package com.uxplima.uxmskyblock.bukkit.acid;

import java.util.Objects;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionType;

import org.jspecify.annotations.Nullable;

public final class AcidWater {

    public static final NamespacedKey CLEAN =
            Objects.requireNonNull(NamespacedKey.fromString("uxmskyblock:clean_water"));
    public static final NamespacedKey FURNACE =
            Objects.requireNonNull(NamespacedKey.fromString("uxmskyblock:purify_water"));
    public static final NamespacedKey BREWING =
            Objects.requireNonNull(NamespacedKey.fromString("uxmskyblock:purify_water_with_coal"));

    public static final NamespacedKey FURNACE_BUCKET =
            Objects.requireNonNull(NamespacedKey.fromString("uxmskyblock:purify_water_bucket"));
    public static final NamespacedKey ACID_CAULDRONS =
            Objects.requireNonNull(NamespacedKey.fromString("uxmskyblock:acid_cauldrons"));

    private static final float FURNACE_EXPERIENCE = 0.1f;
    private static final int FURNACE_TICKS = 200;

    private AcidWater() {
        throw new UnsupportedOperationException("AcidWater is a set of rules about bottles, not a thing to hold");
    }

    public static ItemStack waterBottle() {
        ItemStack bottle = new ItemStack(Material.POTION);
        bottle.editMeta(PotionMeta.class, meta -> meta.setBasePotionType(PotionType.WATER));
        return bottle;
    }

    public static ItemStack cleanBottle() {
        ItemStack bottle = waterBottle();
        bottle.editMeta(PotionMeta.class, meta -> {
            meta.getPersistentDataContainer().set(CLEAN, PersistentDataType.BOOLEAN, true);
            meta.setEnchantmentGlintOverride(true);
        });
        return bottle;
    }

    public static ItemStack cleanBucket() {
        ItemStack bucket = new ItemStack(Material.WATER_BUCKET);
        bucket.editMeta(meta -> {
            meta.getPersistentDataContainer().set(CLEAN, PersistentDataType.BOOLEAN, true);
            meta.setEnchantmentGlintOverride(true);
        });
        return bucket;
    }

    public static boolean isCleanBucket(@Nullable ItemStack item) {
        return item != null
                && item.getType() == Material.WATER_BUCKET
                && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(CLEAN, PersistentDataType.BOOLEAN);
    }

    public static boolean isAcidCauldron(Block cauldron) {
        long[] marked =
                cauldron.getChunk().getPersistentDataContainer().get(ACID_CAULDRONS, PersistentDataType.LONG_ARRAY);
        if (marked == null) {
            return false;
        }
        long key = keyInChunk(cauldron);
        for (long held : marked) {
            if (held == key) {
                return true;
            }
        }
        return false;
    }

    public static void markCauldron(Block cauldron, boolean acid) {
        PersistentDataContainer chunk = cauldron.getChunk().getPersistentDataContainer();
        long[] marked = chunk.getOrDefault(ACID_CAULDRONS, PersistentDataType.LONG_ARRAY, new long[0]);
        long key = keyInChunk(cauldron);
        long[] kept =
                java.util.Arrays.stream(marked).filter(held -> held != key).toArray();
        long[] next = acid
                ? java.util.stream.LongStream.concat(java.util.Arrays.stream(kept), java.util.stream.LongStream.of(key))
                        .toArray()
                : kept;
        if (next.length == 0) {
            chunk.remove(ACID_CAULDRONS);
        } else {
            chunk.set(ACID_CAULDRONS, PersistentDataType.LONG_ARRAY, next);
        }
    }

    private static long keyInChunk(Block block) {
        return ((long) block.getY() << 8) | ((block.getX() & 15L) << 4) | (block.getZ() & 15L);
    }

    public static boolean isWater(@Nullable ItemStack item) {
        return item != null
                && item.getType() == Material.POTION
                && item.getItemMeta() instanceof PotionMeta meta
                && meta.getBasePotionType() == PotionType.WATER
                && !meta.hasCustomEffects();
    }

    public static boolean isClean(@Nullable ItemStack item) {
        if (item == null || !isWater(item)) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(CLEAN, PersistentDataType.BOOLEAN);
    }

    public static boolean isAcid(@Nullable ItemStack item) {
        return isWater(item) && !isClean(item);
    }

    public static FurnaceRecipe furnaceRecipe() {
        return new FurnaceRecipe(FURNACE, cleanBottle(), exactly(waterBottle()), FURNACE_EXPERIENCE, FURNACE_TICKS);
    }

    public static FurnaceRecipe furnaceBucketRecipe() {
        return new FurnaceRecipe(
                FURNACE_BUCKET,
                cleanBucket(),
                exactly(new ItemStack(Material.WATER_BUCKET)),
                FURNACE_EXPERIENCE,
                FURNACE_TICKS);
    }

    @SuppressWarnings("removal")
    private static RecipeChoice exactly(ItemStack item) {
        return new RecipeChoice.ExactChoice(item);
    }
}
