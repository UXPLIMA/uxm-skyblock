package com.uxplima.uxmskyblock.core.application.tradewinds;

import java.time.Instant;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface PlunderPort {

    record Plunder(IslandId raider, IslandId target, Instant at, int items) {
        public Plunder {
            Objects.requireNonNull(raider, "raider");
            Objects.requireNonNull(target, "target");
            Objects.requireNonNull(at, "at");
            if (raider.equals(target)) {
                throw new IllegalArgumentException("a vessel does not plunder itself");
            }
            if (items < 1) {
                throw new IllegalArgumentException("a plunder takes at least one item");
            }
        }
    }

    enum Outcome {
        TAKEN,
        TOO_SOON,
        MOVED
    }

    boolean recent(IslandId raider, IslandId target, Instant since);

    Outcome take(
            Plunder plunder,
            MarketOrdersPort.HoldWrite raiderHold,
            MarketOrdersPort.HoldWrite targetHold,
            Instant since);
}
