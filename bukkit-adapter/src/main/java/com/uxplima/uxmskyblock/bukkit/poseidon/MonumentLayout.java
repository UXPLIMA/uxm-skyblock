package com.uxplima.uxmskyblock.bukkit.poseidon;

import com.uxplima.uxmlib.schematic.Schematic;

public final class MonumentLayout {

    public static final String NAME = "monument";

    public static final String FILE = "schematics/" + NAME + ".schem";

    static final int SIDE = 15;

    static final int HEIGHT = 6;

    private static final String BRICKS = "minecraft:prismarine_bricks";
    private static final String DARK = "minecraft:dark_prismarine";
    private static final String PILLAR = "minecraft:prismarine";
    private static final String LANTERN = "minecraft:sea_lantern";
    private static final String SLAB = "minecraft:prismarine_brick_slab[type=bottom,waterlogged=false]";
    private static final String CHEST = "minecraft:chest[facing=north,type=single,waterlogged=false]";

    private MonumentLayout() {}

    public static Schematic shipped(int dataVersion) {
        int last = SIDE - 1;
        int middle = SIDE / 2;
        Schematic.Builder builder = Schematic.builder(SIDE, HEIGHT, SIDE).dataVersion(dataVersion);
        for (int x = 0; x < SIDE; x++) {
            for (int z = 0; z < SIDE; z++) {
                boolean edge = x == 0 || z == 0 || x == last || z == last;
                boolean corner = (x == 0 || x == last) && (z == 0 || z == last);
                builder.block(x, 0, z, BRICKS);
                if (corner) {
                    for (int y = 1; y < HEIGHT - 1; y++) {
                        builder.block(x, y, z, PILLAR);
                    }
                    builder.block(x, HEIGHT - 1, z, LANTERN);
                    continue;
                }
                if (edge) {
                    boolean door = Math.abs((x == 0 || x == last ? z : x) - middle) <= 1;
                    for (int y = 1; y < HEIGHT - 1; y++) {
                        if (!door || y > 2) {
                            builder.block(x, y, z, DARK);
                        }
                    }
                }
                if (Math.abs(x - middle) > 1 || Math.abs(z - middle) > 1) {
                    builder.block(x, HEIGHT - 1, z, edge ? BRICKS : SLAB);
                }
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == 2 && (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz))) {
                    builder.block(middle + dx, 0, middle + dz, LANTERN);
                }
            }
        }
        builder.block(middle, 1, middle, CHEST);
        return builder.build();
    }
}
