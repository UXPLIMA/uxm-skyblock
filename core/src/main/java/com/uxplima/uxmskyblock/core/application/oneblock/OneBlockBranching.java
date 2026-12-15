package com.uxplima.uxmskyblock.core.application.oneblock;

import java.util.Optional;
import java.util.logging.Level;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.oneblock.OneBlockPhase;
import com.uxplima.uxmskyblock.core.domain.oneblock.OneBlockPhases;

final class OneBlockBranching {

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(OneBlockBranching.class.getName());

    private final OneBlockService host;

    OneBlockBranching(OneBlockService host) {
        this.host = host;
    }

    public java.util.List<String> branchAhead(IslandId islandId) {
        CountedIsland held = host.memory.held(islandId);
        if (held == null) {
            return java.util.List.of();
        }
        OneBlockPhases way = host.memory.routeOf(held);
        long total = held.total.get();
        if (!way.startsAPhase(total + 1)) {
            return java.util.List.of();
        }
        String standing = way.positionAt(total).phase().key();
        return held.picks.containsKey(standing) ? java.util.List.of() : host.phases.optionsAfter(standing);
    }

    public boolean pick(IslandId islandId, String phase, String chosen) {
        CountedIsland held = host.memory.held(islandId);
        if (held == null
                || !host.phases.optionsAfter(phase).contains(chosen)
                || held.picks.putIfAbsent(phase, chosen) != null) {
            return false;
        }
        held.route = null;
        OneBlockService.drawAgain(held);
        return true;
    }

    public boolean storePick(IslandId islandId, String phase) {
        CountedIsland held = host.memory.held(islandId);
        String chosen = held == null ? null : held.picks.get(phase);
        if (chosen == null) {
            return false;
        }
        try {
            host.branches.pick(new OneBlockBranchPort.Pick(islandId, phase, chosen));
            return true;
        } catch (RuntimeException failed) {
            LOGGER.log(
                    Level.WARNING,
                    failed,
                    () -> "Writing the OneBlock pick of island " + islandId + " failed; it is kept in memory.");
            return false;
        }
    }

    public Optional<OneBlockPhase> phaseAhead(IslandId islandId) {
        CountedIsland held = host.memory.held(islandId);
        if (held == null) {
            return Optional.empty();
        }
        long next = held.total.get() + 1;
        OneBlockPhases way = host.memory.routeOf(held);
        return way.startsAPhase(next) ? Optional.of(way.positionAt(next).phase()) : Optional.empty();
    }
}
