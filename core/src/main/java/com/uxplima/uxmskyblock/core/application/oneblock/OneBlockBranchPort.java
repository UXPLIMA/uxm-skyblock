package com.uxplima.uxmskyblock.core.application.oneblock;

import java.util.List;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface OneBlockBranchPort {

    record Pick(IslandId islandId, String phase, String chosen) {
        public Pick {
            Objects.requireNonNull(islandId, "islandId must not be null");
            Objects.requireNonNull(phase, "phase must not be null");
            Objects.requireNonNull(chosen, "chosen must not be null");
        }
    }

    List<Pick> findAll();

    List<Pick> find(IslandId islandId);

    void pick(Pick pick);

    void clear(IslandId islandId);

    OneBlockBranchPort NONE = new OneBlockBranchPort() {
        @Override
        public List<Pick> findAll() {
            return List.of();
        }

        @Override
        public List<Pick> find(IslandId islandId) {
            return List.of();
        }

        @Override
        public void pick(Pick pick) {}

        @Override
        public void clear(IslandId islandId) {}
    };
}
