package com.uxplima.uxmskyblock.core.application.parkour;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import org.jspecify.annotations.Nullable;

public interface ParkourDirectoryPort {

    record Listing(
            IslandId course,
            @Nullable String name,
            UUID owner,
            ParkourTagsPort.Tags tags,
            double stars,
            int ratings,
            @Nullable Long record,
            long runs) {

        public Listing {
            Objects.requireNonNull(course, "course must not be null");
            Objects.requireNonNull(owner, "owner must not be null");
            Objects.requireNonNull(tags, "tags must not be null");
        }
    }

    List<Listing> directory(int limit);
}
