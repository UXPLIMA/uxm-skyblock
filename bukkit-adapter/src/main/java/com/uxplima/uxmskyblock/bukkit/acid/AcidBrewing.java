package com.uxplima.uxmskyblock.bukkit.acid;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.inventory.BrewingRecipe;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.RecipeChoice;

import io.papermc.paper.potion.PotionMix;

public final class AcidBrewing {

    private static final boolean RECIPES = hasBrewingRecipes();

    private AcidBrewing() {
        throw new UnsupportedOperationException("AcidBrewing only adds and removes one brewing recipe");
    }

    public static void add(Server server) {
        if (RECIPES) {
            Recipes.add(server);
        } else {
            Brewer.add(server);
        }
    }

    public static void remove() {
        if (RECIPES) {
            Bukkit.removeRecipe(AcidWater.BREWING);
        } else {
            Brewer.remove();
        }
    }

    private static boolean hasBrewingRecipes() {
        try {
            Class.forName("org.bukkit.inventory.BrewingRecipe", false, AcidBrewing.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private static final class Recipes {
        static void add(Server server) {
            server.addRecipe(new BrewingRecipe(
                    AcidWater.BREWING,
                    AcidWater.cleanBottle(),
                    RecipeChoice.predicateChoice(AcidWater::isAcid, AcidWater.waterBottle()),
                    RecipeChoice.itemType(ItemType.COAL, ItemType.CHARCOAL)));
        }
    }

    @SuppressWarnings({"removal", "deprecation"})
    private static final class Brewer {
        static void add(Server server) {
            server.getPotionBrewer()
                    .addPotionMix(new PotionMix(
                            AcidWater.BREWING,
                            AcidWater.cleanBottle(),
                            PotionMix.createPredicateChoice(AcidWater::isAcid),
                            new RecipeChoice.MaterialChoice(Material.COAL, Material.CHARCOAL)));
        }

        static void remove() {
            Bukkit.getPotionBrewer().removePotionMix(AcidWater.BREWING);
        }
    }
}
