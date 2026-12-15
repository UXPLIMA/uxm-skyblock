package com.uxplima.uxmskyblock.core.application.parkour;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import org.jspecify.annotations.Nullable;

public interface ParkourTagsPort {

    record Tags(@Nullable String difficulty, @Nullable String category) {

        public static final Tags NONE = new Tags(null, null);
    }

    record Rating(double average, int count) {

        public static final Rating NONE = new Rating(0, 0);
    }

    Tags tags(IslandId course);

    void tag(IslandId course, Tags tags);

    Rating rating(IslandId course);

    void rate(IslandId course, PlayerUuid runner, int stars);
}
