package com.uxplima.uxmskyblock.core.application.oneblock;

import java.util.List;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface OneBlockRewardPort {

    record Paid(IslandId islandId, String phase, String reward, long cycle) {
        public Paid {
            Objects.requireNonNull(islandId, "islandId must not be null");
            Objects.requireNonNull(phase, "phase must not be null");
            Objects.requireNonNull(reward, "reward must not be null");
        }
    }

    List<Paid> findAll();

    List<Paid> find(IslandId islandId);

    boolean pay(IslandId islandId, String phase, String reward, long cycle);

    void clear(IslandId islandId);

    OneBlockRewardPort NONE = new OneBlockRewardPort() {
        @Override
        public List<Paid> findAll() {
            return List.of();
        }

        @Override
        public List<Paid> find(IslandId islandId) {
            return List.of();
        }

        @Override
        public boolean pay(IslandId islandId, String phase, String reward, long cycle) {
            return true;
        }

        @Override
        public void clear(IslandId islandId) {}
    };
}
