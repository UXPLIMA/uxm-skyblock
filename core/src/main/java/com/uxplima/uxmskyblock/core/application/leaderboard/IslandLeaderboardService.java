package com.uxplima.uxmskyblock.core.application.leaderboard;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.leaderboard.LeaderboardCategory;
import com.uxplima.uxmskyblock.core.domain.leaderboard.LeaderboardEntry;

public final class IslandLeaderboardService {

    public static final Duration DEFAULT_FRESHNESS = Duration.ofSeconds(60);

    private record Board(List<LeaderboardEntry> entries, Instant readAt) {}

    private final IslandLeaderboardPort leaderboardPort;
    private final int defaultCacheCapacity;
    private final Duration freshness;
    private final Clock clock;
    private final Map<LeaderboardCategory, Board> cachedRankings = new ConcurrentHashMap<>();

    public IslandLeaderboardService(IslandLeaderboardPort leaderboardPort, int defaultCacheCapacity) {
        this(leaderboardPort, defaultCacheCapacity, DEFAULT_FRESHNESS, Clock.systemUTC());
    }

    public IslandLeaderboardService(IslandLeaderboardPort leaderboardPort) {
        this(leaderboardPort, 100);
    }

    public IslandLeaderboardService(
            IslandLeaderboardPort leaderboardPort, int defaultCacheCapacity, Duration freshness, Clock clock) {
        this.leaderboardPort = Objects.requireNonNull(leaderboardPort, "leaderboardPort");
        this.defaultCacheCapacity = Math.max(10, defaultCacheCapacity);
        this.freshness = Objects.requireNonNull(freshness, "freshness must not be null");
        if (freshness.isNegative()) {
            throw new IllegalArgumentException("freshness must not be negative: " + freshness);
        }
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public List<LeaderboardEntry> getTop(LeaderboardCategory category, int limit) {
        Objects.requireNonNull(category, "category");
        if (limit <= 0) {
            return List.of();
        }

        List<LeaderboardEntry> entries = current(category);

        if (entries.isEmpty() || limit >= entries.size()) {
            return Collections.unmodifiableList(entries);
        }
        return Collections.unmodifiableList(entries.subList(0, limit));
    }

    public OptionalInt getRank(LeaderboardCategory category, IslandId islandId) {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(islandId, "islandId");

        List<LeaderboardEntry> entries = getTop(category, defaultCacheCapacity);
        for (LeaderboardEntry entry : entries) {
            if (entry.islandId().equals(islandId)) {
                return OptionalInt.of(entry.rank());
            }
        }
        return OptionalInt.empty();
    }

    public void refresh(LeaderboardCategory category) {
        Objects.requireNonNull(category, "category");
        List<LeaderboardEntry> freshlyFetched = leaderboardPort.fetchTopIslands(category, defaultCacheCapacity);
        cachedRankings.put(category, new Board(freshlyFetched, clock.instant()));
    }

    private List<LeaderboardEntry> current(LeaderboardCategory category) {
        Instant now = clock.instant();
        Board held = cachedRankings.get(category);
        if (held != null && held.readAt().plus(freshness).isAfter(now)) {
            return held.entries();
        }
        List<LeaderboardEntry> fresh = leaderboardPort.fetchTopIslands(category, defaultCacheCapacity);
        cachedRankings.put(category, new Board(fresh, now));
        return fresh;
    }

    public int boardsHeld() {
        return cachedRankings.size();
    }

    public void refreshAll() {
        for (LeaderboardCategory category : LeaderboardCategory.values()) {
            refresh(category);
        }
    }

    public void recordIslandScore(IslandId islandId, long levelScore, long netWorthMinorUnits) {
        Objects.requireNonNull(islandId, "islandId");
        leaderboardPort.updateIslandScore(islandId, levelScore, netWorthMinorUnits);
        refresh(LeaderboardCategory.LEVEL);
        refresh(LeaderboardCategory.WORTH);
    }
}
