package com.uxplima.uxmskyblock.core.application.network;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import com.uxplima.uxmskyblock.core.domain.gamemode.PrimaryGameplayRootRef;
import com.uxplima.uxmskyblock.core.domain.network.NodeHealth;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

@FunctionalInterface
public interface PlacementStrategy {

    Optional<ServerNodeId> selectNode(PrimaryGameplayRootRef rootRef, List<NodeHealth> candidateNodes);

    static PlacementStrategy roundRobin() {
        AtomicInteger counter = new AtomicInteger();
        return (rootRef, candidates) -> {
            List<NodeHealth> active =
                    candidates.stream().filter(NodeHealth::active).toList();
            if (active.isEmpty()) {
                return Optional.empty();
            }
            int idx = Math.abs(counter.getAndIncrement() % active.size());
            return Optional.of(active.get(idx).nodeId());
        };
    }

    static PlacementStrategy leastLoaded() {
        return (rootRef, candidates) -> candidates.stream()
                .filter(NodeHealth::active)
                .min(Comparator.comparingDouble(NodeHealth::loadFactor))
                .map(NodeHealth::nodeId);
    }

    double DEFAULT_MSPT_CEILING = 45.0;

    static PlacementStrategy msptAware() {
        return msptAware(DEFAULT_MSPT_CEILING);
    }

    static PlacementStrategy msptAware(double ceiling) {
        return (rootRef, candidates) -> candidates.stream()
                .filter(n -> n.active() && n.averageMspt() <= ceiling)
                .min(Comparator.comparingDouble(NodeHealth::averageMspt))
                .or(() -> candidates.stream()
                        .filter(NodeHealth::active)
                        .min(Comparator.comparingDouble(NodeHealth::averageMspt)))
                .map(NodeHealth::nodeId);
    }

    static PlacementStrategy capacityWeighted() {
        return (rootRef, candidates) -> candidates.stream()
                .filter(NodeHealth::active)
                .max(Comparator.comparingInt(n -> n.maxCapacity() - n.currentHostedCount()))
                .map(NodeHealth::nodeId);
    }
}
