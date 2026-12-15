package com.uxplima.uxmskyblock.core.application.oneblock;

import java.util.List;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public interface OneBlockContributionPort {

    record Contribution(IslandId islandId, PlayerUuid player, long breaks) {
        public Contribution {
            Objects.requireNonNull(islandId, "islandId must not be null");
            Objects.requireNonNull(player, "player must not be null");
            if (breaks < 0) {
                throw new IllegalArgumentException("breaks must not be negative: " + breaks);
            }
        }
    }

    List<Contribution> findAll();

    void add(IslandId islandId, PlayerUuid player, long breaks);

    void clear(IslandId islandId);

    OneBlockContributionPort NONE = new OneBlockContributionPort() {
        @Override
        public List<Contribution> findAll() {
            return List.of();
        }

        @Override
        public void add(IslandId islandId, PlayerUuid player, long breaks) {}

        @Override
        public void clear(IslandId islandId) {}
    };
}
