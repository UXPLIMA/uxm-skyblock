package com.uxplima.uxmskyblock.core.application.tradewinds;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public interface ContractsPort {

    enum State {
        TAKEN,
        DELIVERED,
        FAILED
    }

    record Held(
            IslandId vessel,
            String contractId,
            String to,
            String item,
            int count,
            PlayerUuid taker,
            Instant due,
            State state) {
        public Held {
            Objects.requireNonNull(vessel, "vessel");
            Objects.requireNonNull(contractId, "contractId");
            Objects.requireNonNull(to, "to");
            Objects.requireNonNull(item, "item");
            Objects.requireNonNull(taker, "taker");
            Objects.requireNonNull(due, "due");
            Objects.requireNonNull(state, "state");
        }
    }

    List<Held> of(IslandId vessel);

    List<Held> overdue(Instant now);

    boolean take(Held held);

    boolean deliver(IslandId vessel, String contractId, Instant now, MarketOrdersPort.HoldWrite hold);

    boolean fail(IslandId vessel, String contractId);

    ContractsPort NONE = new ContractsPort() {
        @Override
        public List<Held> of(IslandId vessel) {
            return List.of();
        }

        @Override
        public List<Held> overdue(Instant now) {
            return List.of();
        }

        @Override
        public boolean take(Held held) {
            return false;
        }

        @Override
        public boolean deliver(IslandId vessel, String contractId, Instant now, MarketOrdersPort.HoldWrite hold) {
            return false;
        }

        @Override
        public boolean fail(IslandId vessel, String contractId) {
            return false;
        }
    };
}
