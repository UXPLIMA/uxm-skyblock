package com.uxplima.uxmskyblock.core.application.world;

import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.world.RecycledSlot;

public interface SpiralSlotPoolPort {

    Optional<RecycledSlot> claimNextAvailableSlot(String worldName);

    void releaseSlot(long slotIndex, String worldName, int gridX, int gridZ);

    void recordAllocatedSlot(long slotIndex, String worldName, int gridX, int gridZ);

    long countAvailableSlots(String worldName);

    Optional<RecycledSlot> findBySlotIndex(long slotIndex);
}
