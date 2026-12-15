package com.uxplima.uxmskyblock.core.application.leaderboard;

import java.util.List;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface ModeStandingsPort {

    record Standing(IslandId islandId, String name, long value) {

        public Standing {
            Objects.requireNonNull(islandId, "islandId must not be null");
            Objects.requireNonNull(name, "name must not be null");
        }
    }

    List<Standing> mostBroken(int limit);

    List<Standing> fastestCourses(int limit);

    List<Standing> mostEarned(int limit);

    List<Standing> mostChunks(int limit);
}
