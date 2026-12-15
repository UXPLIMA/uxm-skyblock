package com.uxplima.uxmskyblock.core.application.acid;

import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class AcidIslandService {

    private final AcidIslandsPort port;
    private final Map<IslandId, Integer> seaLevels = new ConcurrentHashMap<>();

    public AcidIslandService(AcidIslandsPort port) {
        this.port = Objects.requireNonNull(port, "port must not be null");
    }

    public int prime() {
        Map<IslandId, Integer> all = port.findAll();
        all.forEach(seaLevels::putIfAbsent);
        return all.size();
    }

    public void add(IslandId islandId, int seaLevel) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        port.add(islandId, seaLevel);
        seaLevels.putIfAbsent(islandId, seaLevel);
    }

    public OptionalInt seaLevel(IslandId islandId) {
        Integer level = seaLevels.get(islandId);
        return level == null ? OptionalInt.empty() : OptionalInt.of(level);
    }

    public void forget(IslandId islandId) {
        OptionalInt stored = port.find(islandId);
        if (stored.isPresent()) {
            seaLevels.put(islandId, stored.getAsInt());
        } else {
            seaLevels.remove(islandId);
        }
    }

    public boolean isAcid(IslandId islandId) {
        return seaLevels.containsKey(islandId);
    }
}
