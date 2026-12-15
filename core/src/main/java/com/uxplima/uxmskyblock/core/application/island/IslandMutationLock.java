package com.uxplima.uxmskyblock.core.application.island;

import java.util.Objects;
import java.util.function.Supplier;

import com.uxplima.uxmskyblock.core.application.lock.KeyedMutationLock;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class IslandMutationLock {

    private final KeyedMutationLock<IslandId> locks = new KeyedMutationLock<>();

    public <T> T inside(IslandId islandId, Supplier<T> work) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        return locks.inside(islandId, work);
    }

    public void inside(IslandId islandId, Runnable work) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        locks.inside(islandId, work);
    }

    public boolean isHeld(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        return locks.isHeld(islandId);
    }

    public int held() {
        return locks.held();
    }
}
