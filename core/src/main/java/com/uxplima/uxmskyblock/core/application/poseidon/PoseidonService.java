package com.uxplima.uxmskyblock.core.application.poseidon;

import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class PoseidonService {

    private final PoseidonIslandsPort port;
    private final Set<IslandId> islands = ConcurrentHashMap.newKeySet();

    public PoseidonService(PoseidonIslandsPort port) {
        this.port = Objects.requireNonNull(port, "port must not be null");
    }

    public int prime() {
        Set<IslandId> all = port.findAll();
        islands.addAll(all);
        return all.size();
    }

    public void start(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        port.add(islandId);
        islands.add(islandId);
    }

    public boolean isPoseidon(IslandId islandId) {
        return islands.contains(islandId);
    }

    public void forget(IslandId islandId) {
        if (port.exists(islandId)) {
            islands.add(islandId);
        } else {
            islands.remove(islandId);
        }
    }
}
