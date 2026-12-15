package com.uxplima.uxmskyblock.core.application.tradewinds;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public interface VoyagesPort {

    record Voyage(String portId, Instant arrivesAt) {
        public Voyage {
            Objects.requireNonNull(portId, "portId");
            Objects.requireNonNull(arrivesAt, "arrivesAt");
        }
    }

    Optional<Voyage> voyage(IslandId vessel);

    boolean setSail(IslandId vessel, long leaseEpoch, ServerNodeId node, Voyage voyage);
}
