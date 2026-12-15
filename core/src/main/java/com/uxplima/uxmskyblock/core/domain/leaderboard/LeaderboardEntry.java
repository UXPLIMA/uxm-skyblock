package com.uxplima.uxmskyblock.core.domain.leaderboard;

import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public record LeaderboardEntry(
        int rank, IslandId islandId, String islandName, long score, String formattedScore, boolean named) {

    public LeaderboardEntry(int rank, IslandId islandId, String islandName, long score, String formattedScore) {
        this(rank, islandId, islandName, score, formattedScore, true);
    }

    public LeaderboardEntry {
        Objects.requireNonNull(islandId, "islandId");
        Objects.requireNonNull(islandName, "islandName");
        Objects.requireNonNull(formattedScore, "formattedScore");
        if (rank <= 0) {
            throw new IllegalArgumentException("rank must be positive: " + rank);
        }
    }
}
