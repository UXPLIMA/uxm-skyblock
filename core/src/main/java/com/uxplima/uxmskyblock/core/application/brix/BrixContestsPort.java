package com.uxplima.uxmskyblock.core.application.brix;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.brix.Contest;
import com.uxplima.uxmskyblock.core.domain.brix.ContestPayout;
import com.uxplima.uxmskyblock.core.domain.brix.ContestStanding;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public interface BrixContestsPort {

    Optional<Contest> latest();

    Optional<Contest> find(int contest);

    void open(Contest contest);

    void close(int contest);

    boolean enter(int contest, IslandId island);

    Set<IslandId> entries(int contest);

    void vote(int contest, IslandId island, PlayerUuid voter, int stars);

    OptionalInt voteOf(int contest, IslandId island, PlayerUuid voter);

    List<ContestStanding> standings(int contest);

    void settle(int contest, List<ContestPayout> payouts);

    List<ContestPayout> unpaid(PlayerUuid player);

    boolean markPaid(ContestPayout payout);
}
