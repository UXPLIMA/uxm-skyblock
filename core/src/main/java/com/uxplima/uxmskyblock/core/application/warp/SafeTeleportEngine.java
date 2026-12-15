package com.uxplima.uxmskyblock.core.application.warp;

import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.warp.UnsafeTeleportDestinationException;
import com.uxplima.uxmskyblock.core.domain.warp.WarpLocation;
import org.jspecify.annotations.Nullable;

public final class SafeTeleportEngine {

    public static final int DEFAULT_SEARCH_RADIUS = 5;
    public static final String ERROR_UNSAFE_DESTINATION = "teleport.unsafe_destination";

    private final int searchRadius;

    public SafeTeleportEngine() {
        this(DEFAULT_SEARCH_RADIUS);
    }

    public SafeTeleportEngine(int searchRadius) {
        if (searchRadius < 0) {
            throw new IllegalArgumentException("searchRadius cannot be negative: " + searchRadius);
        }
        this.searchRadius = searchRadius;
    }

    public int searchRadius() {
        return searchRadius;
    }

    public WarpLocation verifyOrFindSafeSpot(WarpLocation requested, SafeBlockInspector inspector) {
        Objects.requireNonNull(requested, "requested must not be null");
        Objects.requireNonNull(inspector, "inspector must not be null");

        int bx = requested.blockX();
        int by = requested.blockY();
        int bz = requested.blockZ();
        String world = requested.worldName();

        if (isSpotSafe(world, bx, by, bz, inspector)) {
            return requested;
        }

        WarpLocation safeAlternative =
                findNearestSafeSpot(world, bx, by, bz, requested.yaw(), requested.pitch(), inspector);
        if (safeAlternative != null) {
            return safeAlternative;
        }

        throw new UnsafeTeleportDestinationException(requested, ERROR_UNSAFE_DESTINATION);
    }

    public boolean isSpotSafe(String world, int bx, int by, int bz, SafeBlockInspector inspector) {
        if (!inspector.isWithinWorldBounds(world, by - 1)
                || !inspector.isWithinWorldBounds(world, by)
                || !inspector.isWithinWorldBounds(world, by + 1)) {
            return false;
        }

        if (!inspector.isSolidFloor(world, bx, by - 1, bz) || inspector.isHazardous(world, bx, by - 1, bz)) {
            return false;
        }

        if (!inspector.isPassable(world, bx, by, bz) || inspector.isHazardous(world, bx, by, bz)) {
            return false;
        }

        if (!inspector.isPassable(world, bx, by + 1, bz) || inspector.isHazardous(world, bx, by + 1, bz)) {
            return false;
        }

        return true;
    }

    private @Nullable WarpLocation findNearestSafeSpot(
            String world, int originX, int originY, int originZ, float yaw, float pitch, SafeBlockInspector inspector) {
        Candidate best = null;
        int r = searchRadius;

        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    int tx = originX + dx;
                    int ty = originY + dy;
                    int tz = originZ + dz;

                    if (isSpotSafe(world, tx, ty, tz, inspector)) {
                        int distSq = dx * dx + dy * dy + dz * dz;
                        if (best == null || distSq < best.distSq) {
                            best = new Candidate(tx, ty, tz, distSq);
                        }
                    }
                }
            }
        }

        if (best == null) {
            return null;
        }

        return new WarpLocation(world, best.x + 0.5, best.y, best.z + 0.5, yaw, pitch);
    }

    private record Candidate(int x, int y, int z, int distSq) {}
}
