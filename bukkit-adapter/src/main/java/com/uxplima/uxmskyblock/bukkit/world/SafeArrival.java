package com.uxplima.uxmskyblock.bukkit.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

public final class SafeArrival {

    public static final int REACH = 64;

    private static final Set<Material> HURTS = Set.of(
            Material.LAVA,
            Material.MAGMA_BLOCK,
            Material.CACTUS,
            Material.FIRE,
            Material.SOUL_FIRE,
            Material.CAMPFIRE,
            Material.SOUL_CAMPFIRE,
            Material.SWEET_BERRY_BUSH,
            Material.POWDER_SNOW,
            Material.POINTED_DRIPSTONE,
            Material.WITHER_ROSE);

    private SafeArrival() {
        throw new UnsupportedOperationException("SafeArrival is a rule about blocks, not a thing to hold");
    }

    public static OptionalInt standingY(World world, int x, int feet, int z) {
        return standingY(world, x, feet, z, false);
    }

    public static OptionalInt standingY(World world, int x, int feet, int z, boolean underwater) {
        for (int distance = 0; distance <= REACH; distance++) {
            if (safe(world, x, feet + distance, z, underwater)) {
                return OptionalInt.of(feet + distance);
            }
            if (distance > 0 && safe(world, x, feet - distance, z, underwater)) {
                return OptionalInt.of(feet - distance);
            }
        }
        return OptionalInt.empty();
    }

    public record Spot(int x, int y, int z) {}

    public static Optional<Spot> standingInChunk(World world, int x, int feet, int z, boolean underwater) {
        OptionalInt here = standingY(world, x, feet, z, underwater);
        if (here.isPresent() && (underwater || !underTheSea(world, x, here.getAsInt(), z))) {
            return Optional.of(new Spot(x, here.getAsInt(), z));
        }
        int baseX = Math.floorDiv(x, 16) * 16;
        int baseZ = Math.floorDiv(z, 16) * 16;
        List<Spot> columns = new ArrayList<>();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                columns.add(new Spot(baseX + dx, 0, baseZ + dz));
            }
        }
        columns.sort(Comparator.comparingInt(
                column -> (column.x() - x) * (column.x() - x) + (column.z() - z) * (column.z() - z)));
        for (Spot column : columns) {
            int top = world.getHighestBlockYAt(column.x(), column.z()) + 1;
            if (safe(world, column.x(), top, column.z(), underwater)) {
                return Optional.of(new Spot(column.x(), top, column.z()));
            }
        }
        return Optional.empty();
    }

    private static boolean underTheSea(World world, int x, int feet, int z) {
        Block top = world.getHighestBlockAt(x, z);
        return top.isLiquid() && feet <= top.getY();
    }

    public static OptionalInt onTheWater(World world, int x, int z) {
        Block top = world.getHighestBlockAt(x, z);
        return top.getType() == Material.WATER ? OptionalInt.of(top.getY() + 1) : OptionalInt.empty();
    }

    public static void makeRoom(World world, int x, int feet, int z) {
        makeRoom(world, x, feet, z, false);
    }

    public static void makeRoom(World world, int x, int feet, int z, boolean underwater) {
        for (int y = feet; y <= feet + 1; y++) {
            Block block = world.getBlockAt(x, y, z);
            if (!roomAt(block, underwater)) {
                block.setType(underwater ? Material.WATER : Material.AIR, false);
            }
        }
    }

    public static boolean safe(World world, int x, int y, int z) {
        return safe(world, x, y, z, false);
    }

    public static boolean safe(World world, int x, int y, int z, boolean underwater) {
        int top = world.getMinHeight() + world.getLogicalHeight();
        if (y - 1 < world.getMinHeight() || y + 1 >= Math.min(world.getMaxHeight(), top)) {
            return false;
        }
        Block ground = world.getBlockAt(x, y - 1, z);
        return ground.getType().isSolid()
                && !HURTS.contains(ground.getType())
                && roomAt(world.getBlockAt(x, y, z), underwater)
                && roomAt(world.getBlockAt(x, y + 1, z), underwater);
    }

    private static boolean roomAt(Block block, boolean underwater) {
        Material type = block.getType();
        if (type.isSolid() || HURTS.contains(type)) {
            return false;
        }
        return !block.isLiquid() || (underwater && type == Material.WATER);
    }
}
