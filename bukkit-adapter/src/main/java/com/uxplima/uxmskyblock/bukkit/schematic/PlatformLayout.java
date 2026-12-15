package com.uxplima.uxmskyblock.bukkit.schematic;

import java.util.Objects;

import org.bukkit.Material;
import org.bukkit.World;

import com.uxplima.uxmlib.schematic.Schematic;
import com.uxplima.uxmlib.schematic.Vec3i;
import com.uxplima.uxmskyblock.core.domain.dimension.IslandDimensionType;

public record PlatformLayout(Material top, Material below, Material feature) {

    static final int REACH = 2;

    static final int FEATURE_OFFSET = -2;

    public PlatformLayout {
        Objects.requireNonNull(top, "top must not be null");
        Objects.requireNonNull(below, "below must not be null");
        Objects.requireNonNull(feature, "feature must not be null");
    }

    public static PlatformLayout ofPreset(String presetId) {
        return switch (presetId) {
            case "desert", "poseidon", "poseidon_ruin", "poseidon_ruins" ->
                new PlatformLayout(
                        Material.SAND,
                        Material.SANDSTONE,
                        presetId.equals("desert") ? Material.CACTUS : Material.SEA_LANTERN);
            case "nether" -> new PlatformLayout(Material.NETHERRACK, Material.BASALT, Material.CRIMSON_FUNGUS);
            case "cave", "caveblock" -> new PlatformLayout(Material.DEEPSLATE, Material.STONE, Material.LANTERN);
            default -> new PlatformLayout(Material.GRASS_BLOCK, Material.DIRT, Material.OAK_SAPLING);
        };
    }

    public static PlatformLayout ofDimension(IslandDimensionType dimension) {
        return switch (dimension) {
            case NETHER -> new PlatformLayout(Material.NETHER_BRICKS, Material.BASALT, Material.GLOWSTONE);
            case THE_END -> new PlatformLayout(Material.END_STONE_BRICKS, Material.END_STONE, Material.END_ROD);
            default -> new PlatformLayout(Material.GRASS_BLOCK, Material.DIRT, Material.TORCH);
        };
    }

    public void lay(World world, int centerX, int y, int centerZ) {
        Objects.requireNonNull(world, "world must not be null");
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                world.getBlockAt(centerX + dx, y - 2, centerZ + dz).setType(Material.BEDROCK);
                world.getBlockAt(centerX + dx, y - 1, centerZ + dz).setType(below);
                world.getBlockAt(centerX + dx, y, centerZ + dz).setType(top);
            }
        }
        world.getBlockAt(centerX + FEATURE_OFFSET, y + 1, centerZ + FEATURE_OFFSET)
                .setType(feature);
        world.getBlockAt(centerX + 1, y + 1, centerZ).setType(Material.CHEST);
    }

    public Schematic schematic(int dataVersion) {
        int side = 2 * REACH + 1;
        Schematic.Builder builder = Schematic.builder(side, 4, side)
                .offset(new Vec3i(-REACH, -2, -REACH))
                .dataVersion(dataVersion);
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                builder.block(x, 0, z, state(Material.BEDROCK));
                builder.block(x, 1, z, state(below));
                builder.block(x, 2, z, state(top));
            }
        }
        builder.block(REACH + FEATURE_OFFSET, 3, REACH + FEATURE_OFFSET, state(feature));
        builder.block(REACH + 1, 3, REACH, state(Material.CHEST));
        return builder.build();
    }

    private static String state(Material material) {
        return material.createBlockData().getAsString();
    }
}
