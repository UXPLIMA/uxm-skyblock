package com.uxplima.uxmskyblock.core.application.leaderboard;

import java.util.List;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.leaderboard.LeaderboardCategory;
import com.uxplima.uxmskyblock.core.domain.leaderboard.LeaderboardEntry;

public interface IslandLeaderboardPort {

    List<LeaderboardEntry> fetchTopIslands(LeaderboardCategory category, int limit);

    void updateIslandScore(IslandId islandId, long levelScore, long netWorthMinorUnits);
}
