package com.uxplima.uxmskyblock.core.domain.world;

import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

public record RecycledSlot(
        long slotIndex,
        String worldName,
        int gridX,
        int gridZ,
        boolean isAllocated,
        @Nullable Instant vacatedAt) {

    public RecycledSlot {
        Objects.requireNonNull(worldName, "worldName must not be null");
    }

    public static RecycledSlot allocated(long slotIndex, String worldName, int gridX, int gridZ) {
        return new RecycledSlot(slotIndex, worldName, gridX, gridZ, true, null);
    }

    public static RecycledSlot vacated(long slotIndex, String worldName, int gridX, int gridZ, Instant vacatedAt) {
        return new RecycledSlot(
                slotIndex,
                worldName,
                gridX,
                gridZ,
                false,
                Objects.requireNonNull(vacatedAt, "vacatedAt must not be null"));
    }
}
