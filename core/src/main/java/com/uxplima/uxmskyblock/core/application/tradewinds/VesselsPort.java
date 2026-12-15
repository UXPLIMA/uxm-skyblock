package com.uxplima.uxmskyblock.core.application.tradewinds;

import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface VesselsPort {

    Set<IslandId> findAll();

    boolean exists(IslandId islandId);

    void add(IslandId islandId);

    java.util.Optional<Cargo> cargo(IslandId islandId);

    @SuppressWarnings("ArrayRecordComponent")
    record Cargo(byte[] items, long version) {
        public Cargo {
            items = java.util.Arrays.copyOf(java.util.Objects.requireNonNull(items, "items"), items.length);
        }

        @Override
        public byte[] items() {
            return java.util.Arrays.copyOf(items, items.length);
        }
    }
}
