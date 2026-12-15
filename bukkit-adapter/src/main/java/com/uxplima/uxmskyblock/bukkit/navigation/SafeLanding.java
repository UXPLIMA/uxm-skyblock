package com.uxplima.uxmskyblock.bukkit.navigation;

import java.util.Objects;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

public final class SafeLanding {

    static final int MAX_RISE = 16;

    private SafeLanding() {}

    public static Location clear(Location at) {
        Objects.requireNonNull(at, "at");
        World world = Objects.requireNonNull(at.getWorld(), "at has no world");
        int x = at.getBlockX();
        int z = at.getBlockZ();
        int feet = at.getBlockY();
        for (int rise = 0; rise <= MAX_RISE; rise++) {
            if (open(world.getBlockAt(x, feet + rise, z)) && open(world.getBlockAt(x, feet + rise + 1, z))) {
                if (rise == 0) {
                    return at;
                }
                Location raised = at.clone();
                raised.setY(feet + rise);
                return raised;
            }
        }
        return at;
    }

    private static boolean open(Block block) {
        return !block.getType().isSolid();
    }
}
