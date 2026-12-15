package com.uxplima.uxmskyblock.core.application.tradewinds;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface VoyageEventsPort {

    enum Hazard {
        STORM,
        PIRATES,
        FIND,
        CUSTOMS
    }

    record Planned(IslandId vessel, Hazard hazard, String portId, Instant at) {
        public Planned {
            Objects.requireNonNull(vessel, "vessel");
            Objects.requireNonNull(hazard, "hazard");
            Objects.requireNonNull(portId, "portId");
            Objects.requireNonNull(at, "at");
        }
    }

    void plan(IslandId vessel, List<Planned> events);

    List<Planned> due(Instant now);

    boolean claim(Planned event);

    boolean stow(Planned find, MarketOrdersPort.HoldWrite hold);

    VoyageEventsPort NONE = new VoyageEventsPort() {
        @Override
        public void plan(IslandId vessel, List<Planned> events) {}

        @Override
        public List<Planned> due(Instant now) {
            return List.of();
        }

        @Override
        public boolean claim(Planned event) {
            return false;
        }

        @Override
        public boolean stow(Planned find, MarketOrdersPort.HoldWrite hold) {
            return false;
        }
    };
}
