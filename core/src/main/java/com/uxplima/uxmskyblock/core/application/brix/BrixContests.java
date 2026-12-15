package com.uxplima.uxmskyblock.core.application.brix;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import com.uxplima.uxmskyblock.core.domain.brix.Contest;
import com.uxplima.uxmskyblock.core.domain.brix.ContestPayout;
import com.uxplima.uxmskyblock.core.domain.brix.ContestStanding;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public final class BrixContests {

    public enum Outcome {
        DONE,
        NONE,
        UNDER_WAY,
        WRONG_PHASE,
        ALREADY,
        NOT_ENTERED,
        BAD_STARS
    }

    private final BrixContestsPort port;
    private final Clock clock;

    public BrixContests(BrixContestsPort port, Clock clock) {
        this.port = Objects.requireNonNull(port, "port must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public Optional<Contest> current() {
        return port.latest().filter(contest -> !contest.settled());
    }

    public Optional<Contest> latest() {
        return port.latest();
    }

    public Optional<Contest> find(int contest) {
        return port.find(contest);
    }

    public Outcome open(String theme, Duration build, Duration vote) {
        if (current().isPresent()) {
            return Outcome.UNDER_WAY;
        }
        Instant now = clock.instant();
        int number = port.latest().map(Contest::number).orElse(0) + 1;
        port.open(new Contest(
                number, theme.strip(), now, now.plus(build), now.plus(build).plus(vote), false));
        return Outcome.DONE;
    }

    public Outcome close() {
        Optional<Contest> under = current();
        if (under.isEmpty()) {
            return Outcome.NONE;
        }
        port.close(under.get().number());
        return Outcome.DONE;
    }

    public Outcome enter(IslandId plot) {
        Optional<Contest> under = current();
        if (under.isEmpty()) {
            return Outcome.NONE;
        }
        if (under.get().phaseAt(clock.instant()) != Contest.Phase.BUILDING) {
            return Outcome.WRONG_PHASE;
        }
        return port.enter(under.get().number(), plot) ? Outcome.DONE : Outcome.ALREADY;
    }

    public Outcome vote(IslandId plot, PlayerUuid voter, int stars, int most) {
        Optional<Contest> under = current();
        if (under.isEmpty()) {
            return Outcome.NONE;
        }
        if (under.get().phaseAt(clock.instant()) != Contest.Phase.VOTING) {
            return Outcome.WRONG_PHASE;
        }
        if (stars < 1 || stars > most) {
            return Outcome.BAD_STARS;
        }
        if (!port.entries(under.get().number()).contains(plot)) {
            return Outcome.NOT_ENTERED;
        }
        port.vote(under.get().number(), plot, voter, stars);
        return Outcome.DONE;
    }

    public boolean entered(IslandId plot) {
        return current()
                .map(contest -> port.entries(contest.number()).contains(plot))
                .orElse(false);
    }

    public List<ContestStanding> standings(int contest) {
        List<ContestStanding> all = new ArrayList<>(port.standings(contest));
        all.sort(Comparator.comparingDouble(ContestStanding::average)
                .reversed()
                .thenComparing(Comparator.comparingInt(ContestStanding::votes).reversed())
                .thenComparing(standing -> standing.island().value().toString()));
        return all;
    }

    public Optional<Settled> settleIfDue(
            int placesPaid, int minVotes, Function<IslandId, Map<PlayerUuid, Instant>> members) {
        Optional<Contest> under = current();
        if (under.isEmpty() || under.get().phaseAt(clock.instant()) != Contest.Phase.ENDED) {
            return Optional.empty();
        }
        Contest contest = under.get();
        List<ContestStanding> all = standings(contest.number());
        List<ContestStanding> placed =
                all.stream().filter(standing -> standing.votes() >= minVotes).toList();
        List<ContestPayout> payouts = new ArrayList<>();
        for (int at = 0; at < placed.size(); at++) {
            IslandId plot = placed.get(at).island();
            for (Map.Entry<PlayerUuid, Instant> member : members.apply(plot).entrySet()) {
                if (member.getValue().isAfter(contest.buildsUntil())) {
                    continue;
                }
                payouts.add(new ContestPayout(contest.number(), plot, member.getKey(), ContestPayout.ENTERED));
                if (at < placesPaid) {
                    payouts.add(new ContestPayout(contest.number(), plot, member.getKey(), at + 1));
                }
            }
        }
        port.settle(contest.number(), payouts);
        return Optional.of(new Settled(contest.settle(), placed, all.size()));
    }

    public List<ContestPayout> unpaid(PlayerUuid player) {
        return port.unpaid(player);
    }

    public boolean markPaid(ContestPayout payout) {
        return port.markPaid(payout);
    }

    public record Settled(Contest contest, List<ContestStanding> standings, int entered) {

        public Settled {
            Objects.requireNonNull(contest, "contest must not be null");
            standings = List.copyOf(standings);
        }
    }
}
