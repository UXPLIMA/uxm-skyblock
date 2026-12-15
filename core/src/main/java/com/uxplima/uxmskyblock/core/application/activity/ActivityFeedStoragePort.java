package com.uxplima.uxmskyblock.core.application.activity;

import java.util.List;

import com.uxplima.uxmskyblock.core.domain.activity.ActivityEvent;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityQuery;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityTotal;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityTotals;

public interface ActivityFeedStoragePort {

    void appendEvent(ActivityEvent event);

    List<ActivityEvent> findEventsByInstanceId(String instanceId, int limit);

    default List<ActivityEvent> find(ActivityQuery query, int offset, int limit) {
        return findEventsByInstanceId(query.instanceId(), Integer.MAX_VALUE).stream()
                .filter(query::reads)
                .skip(Math.max(0, offset))
                .limit(Math.max(0, limit))
                .toList();
    }

    default int count(ActivityQuery query) {
        return (int) findEventsByInstanceId(query.instanceId(), Integer.MAX_VALUE).stream()
                .filter(query::reads)
                .count();
    }

    default List<ActivityTotal> totals(ActivityQuery query) {
        return ActivityTotals.of(findEventsByInstanceId(query.instanceId(), Integer.MAX_VALUE).stream()
                .filter(query::reads)
                .toList());
    }

    int purgeEventsBefore(java.time.Instant before);
}
