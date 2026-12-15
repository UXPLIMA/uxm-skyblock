package com.uxplima.uxmskyblock.core.application.oneblock;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import org.jspecify.annotations.Nullable;

public interface OneBlockWaitPort {

    record Waiting(
            IslandId islandId, String phase, @Nullable Instant until) {
        public Waiting {
            Objects.requireNonNull(islandId, "islandId must not be null");
            Objects.requireNonNull(phase, "phase must not be null");
        }

        public boolean timed() {
            return until != null;
        }
    }

    List<Waiting> findAll();

    Optional<Waiting> find(IslandId islandId);

    void set(Waiting waiting);

    void clear(IslandId islandId);

    OneBlockWaitPort NONE = new OneBlockWaitPort() {
        @Override
        public List<Waiting> findAll() {
            return List.of();
        }

        @Override
        public Optional<Waiting> find(IslandId islandId) {
            return Optional.empty();
        }

        @Override
        public void set(Waiting waiting) {}

        @Override
        public void clear(IslandId islandId) {}
    };
}
