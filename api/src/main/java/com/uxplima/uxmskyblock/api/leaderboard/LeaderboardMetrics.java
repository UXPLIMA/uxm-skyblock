package com.uxplima.uxmskyblock.api.leaderboard;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.uxplima.uxmskyblock.api.NamespacedId;

public interface LeaderboardMetrics {

    void register(LeaderboardMetricProvider provider);

    Optional<LeaderboardMetricProvider> provider(NamespacedId metricId);

    Set<NamespacedId> metrics();

    List<RankedReading> ranked(NamespacedId metricId, int limit);
}
