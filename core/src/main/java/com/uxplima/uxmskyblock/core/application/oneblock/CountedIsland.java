package com.uxplima.uxmskyblock.core.application.oneblock;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import com.uxplima.uxmskyblock.core.domain.oneblock.OneBlockPhases;
import org.jspecify.annotations.Nullable;

final class CountedIsland {
    final OneBlockProgressPort.OneBlockIsland stored;
    final AtomicLong total;
    final AtomicLong unwritten = new AtomicLong();
    final java.util.concurrent.atomic.AtomicBoolean replaced = new java.util.concurrent.atomic.AtomicBoolean();
    final Map<String, Long> paid = new ConcurrentHashMap<>();
    final Map<String, String> picks = new ConcurrentHashMap<>();
    volatile @Nullable OneBlockPhases route;
    final java.util.ArrayDeque<DrawnAhead> ahead = new java.util.ArrayDeque<>();
    final java.util.concurrent.atomic.AtomicReference<OneBlockWaitPort.@Nullable Waiting> waiting =
            new java.util.concurrent.atomic.AtomicReference<>();

    CountedIsland(OneBlockProgressPort.OneBlockIsland stored) {
        this.stored = stored;
        this.total = new AtomicLong(stored.blocksBroken());
    }
}
