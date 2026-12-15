package com.uxplima.uxmskyblock.api;

public interface UxmSkyblockApi {

    UxmSkyblockQuery query();

    UxmSkyblockActions actions();

    com.uxplima.uxmskyblock.api.leaderboard.LeaderboardMetrics leaderboards();

    static UxmSkyblockApi getInstance() {
        return UxmSkyblockApiProvider.get();
    }
}
