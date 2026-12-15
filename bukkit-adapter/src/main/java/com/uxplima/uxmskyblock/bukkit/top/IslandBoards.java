package com.uxplima.uxmskyblock.bukkit.top;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.LongSupplier;

import com.uxplima.uxmlib.board.Board;
import com.uxplima.uxmlib.board.BoardPeriod;
import com.uxplima.uxmlib.board.BoardStore;
import com.uxplima.uxmlib.board.BoardText;
import com.uxplima.uxmlib.board.Ranked;
import com.uxplima.uxmlib.board.Snapshot;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.application.leaderboard.IslandLeaderboardPort;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandMember;
import com.uxplima.uxmskyblock.core.domain.leaderboard.LeaderboardCategory;
import com.uxplima.uxmskyblock.core.domain.leaderboard.LeaderboardEntry;
import org.jspecify.annotations.Nullable;

public final class IslandBoards {

    public static final String LEVEL = "level";

    public static final String WORTH = "worth";

    public static final String BANK = "bank";

    private static final int READ_LIMIT = 100_000;

    private static final Duration READING_LIFETIME = Duration.ofSeconds(5);

    private final IslandLeaderboardPort leaderboard;
    private final IslandStoragePort islands;
    private final Function<UUID, @Nullable String> names;
    private final Clock clock;
    private final LongSupplier pointsPerLevel;
    private final Ranking level;
    private final Ranking worth;
    private final Ranking bank;

    public IslandBoards(
            IslandLeaderboardPort leaderboard,
            IslandStoragePort islands,
            Function<UUID, @Nullable String> names,
            LongSupplier pointsPerLevel) {
        this(leaderboard, islands, names, pointsPerLevel, Clock.systemUTC());
    }

    IslandBoards(
            IslandLeaderboardPort leaderboard,
            IslandStoragePort islands,
            Function<UUID, @Nullable String> names,
            LongSupplier pointsPerLevel,
            Clock clock) {
        this.pointsPerLevel = Objects.requireNonNull(pointsPerLevel, "pointsPerLevel");
        this.leaderboard = Objects.requireNonNull(leaderboard, "leaderboard");
        this.islands = Objects.requireNonNull(islands, "islands");
        this.names = Objects.requireNonNull(names, "names");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.level = new Ranking(LeaderboardCategory.LEVEL);
        this.worth = new Ranking(LeaderboardCategory.WORTH);
        this.bank = new Ranking(LeaderboardCategory.BANK);
    }

    public List<Board> boards() {
        return List.of(Board.snapshot(LEVEL, level), Board.snapshot(WORTH, worth), Board.snapshot(BANK, bank));
    }

    private record Reading(List<Ranked> places, Map<UUID, Long> byPlayer, Instant at) {}

    private final class Ranking implements Snapshot {

        private final LeaderboardCategory category;
        private volatile @Nullable Reading reading;

        Ranking(LeaderboardCategory category) {
            this.category = category;
        }

        private Reading reading() {
            Reading held = reading;
            Instant now = clock.instant();
            if (held != null && Duration.between(held.at(), now).compareTo(READING_LIFETIME) < 0) {
                return held;
            }
            List<Ranked> places = new ArrayList<>();
            Map<UUID, Long> byPlayer = new HashMap<>();
            for (LeaderboardEntry entry : leaderboard.fetchTopIslands(category, READ_LIMIT)) {
                if (entry.score() <= 0) {
                    continue;
                }
                Island island = islands.findIslandById(entry.islandId()).orElse(null);
                if (island == null) {
                    continue;
                }
                UUID owner = island.ownerPlayerUuid().value();
                long score = shown(entry.score());
                places.add(new Ranked(owner, names.apply(owner), score));
                byPlayer.put(owner, score);
                for (IslandMember member : island.members().values()) {
                    byPlayer.put(member.playerUuid().value(), score);
                }
            }
            places.sort(Comparator.comparingLong(Ranked::score).reversed());
            Reading read = new Reading(List.copyOf(places), Map.copyOf(byPlayer), now);
            reading = read;
            return read;
        }

        private long shown(long stored) {
            if (category != LeaderboardCategory.LEVEL) {
                return stored;
            }
            return stored / Math.max(1L, pointsPerLevel.getAsLong());
        }

        @Override
        public List<Ranked> top(int limit) {
            List<Ranked> places = reading().places();
            return places.subList(0, Math.min(limit, places.size()));
        }

        @Override
        public Map<Long, Integer> countByScore() {
            Map<Long, Integer> counts = new HashMap<>();
            for (Ranked place : reading().places()) {
                counts.merge(place.score(), 1, Integer::sum);
            }
            return counts;
        }

        @Override
        public OptionalLong scoreOf(UUID player) {
            Reading held = reading;
            if (held == null) {
                return OptionalLong.empty();
            }
            Long score = held.byPlayer().get(player);
            return OptionalLong.of(score == null ? 0L : score);
        }
    }

    @FunctionalInterface
    public interface Words {
        String of(String key, @Nullable UUID reader, Map<String, String> values);
    }

    public static BoardText text(Words words) {
        Objects.requireNonNull(words, "words");
        return new BoardText() {
            @Override
            public String nobody(@Nullable UUID reader) {
                return words.of("placeholder.nobody", reader, Map.of());
            }

            @Override
            public String none(@Nullable UUID reader) {
                return words.of("placeholder.none", reader, Map.of());
            }

            @Override
            public String resets(@Nullable UUID reader, Left left) {
                return switch (left) {
                    case Left.Days days ->
                        words.of(
                                "placeholder.resets_days",
                                reader,
                                Map.of("days", String.valueOf(days.days()), "hours", String.valueOf(days.hours())));
                    case Left.Hours hours ->
                        words.of(
                                "placeholder.resets_hours",
                                reader,
                                Map.of(
                                        "hours",
                                        String.valueOf(hours.hours()),
                                        "minutes",
                                        String.valueOf(hours.minutes())));
                    case Left.Minutes minutes ->
                        words.of(
                                "placeholder.resets_minutes",
                                reader,
                                Map.of("minutes", String.valueOf(minutes.minutes())));
                };
            }
        };
    }

    public static BoardStore noHistory() {
        return new BoardStore() {
            @Override
            public void add(UUID player, Board board, Map<BoardPeriod, Long> windows, long amount, long at) {}

            @Override
            public List<Ranked> top(Board board, BoardPeriod period, long window, int limit) {
                return List.of();
            }

            @Override
            public Map<Long, Integer> countByScore(Board board, BoardPeriod period, long window) {
                return Map.of();
            }

            @Override
            public Map<Slot, Long> scoresOf(UUID player, Map<BoardPeriod, Long> windows) {
                return Map.of();
            }

            @Override
            public void forgetBefore(BoardPeriod period, long window) {}

            @Override
            public void erase(UUID player) {}

            @Override
            public void name(UUID player, String name) {}
        };
    }
}
