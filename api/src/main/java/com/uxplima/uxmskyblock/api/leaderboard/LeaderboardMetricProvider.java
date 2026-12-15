package com.uxplima.uxmskyblock.api.leaderboard;

import java.util.List;

import com.uxplima.uxmskyblock.api.NamespacedId;

public interface LeaderboardMetricProvider {

    NamespacedId metricId();

    String displayName();

    String owner();

    String rootType();

    SortDirection sortDirection();

    MetricConsistency consistency();

    List<MetricReading> read(int limit);

    default String format(long value) {
        return Long.toString(value);
    }
}
