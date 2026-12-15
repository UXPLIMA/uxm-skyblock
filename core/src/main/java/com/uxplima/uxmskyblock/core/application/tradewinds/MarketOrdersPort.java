package com.uxplima.uxmskyblock.core.application.tradewinds;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public interface MarketOrdersPort {

    enum Kind {
        SALE,
        PURCHASE
    }

    enum State {
        OWED,
        PAYING,
        REFUNDING,
        DONE,
        CANCELLED,
        REFUNDED;

        public boolean settled() {
            return this == DONE || this == CANCELLED || this == REFUNDED;
        }
    }

    record Order(
            UUID id,
            IslandId vessel,
            String portId,
            Kind kind,
            String item,
            int count,
            long amount,
            PlayerUuid actor,
            State state,
            int attempts) {
        public Order {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(vessel, "vessel");
            Objects.requireNonNull(portId, "portId");
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(item, "item");
            Objects.requireNonNull(actor, "actor");
            Objects.requireNonNull(state, "state");
            if (count < 1 || amount < 0 || attempts < 0) {
                throw new IllegalArgumentException("an order moves at least one item, for no less than nothing");
            }
        }
    }

    @SuppressWarnings("ArrayRecordComponent")
    record HoldWrite(long leaseEpoch, ServerNodeId node, long cargoVersion, byte[] cargoAfter) {
        public HoldWrite {
            Objects.requireNonNull(node, "node");
            cargoAfter = cargoAfter.clone();
        }

        @Override
        public byte[] cargoAfter() {
            return cargoAfter.clone();
        }
    }

    boolean recordSale(Order order, HoldWrite hold);

    void recordPurchase(Order order);

    boolean deliver(UUID orderId, HoldWrite hold);

    void attempt(UUID orderId, int attempt);

    boolean settle(UUID orderId, State from, State to);

    Optional<Order> find(UUID orderId);

    List<Order> open(IslandId vessel);

    List<IslandId> vesselsWithOpenOrders();

    long standing(IslandId vessel, String portId);

    long tradeVolume(IslandId vessel);

    boolean setTradeVolume(IslandId vessel, long volume);

    void setStanding(IslandId vessel, String portId, long standing);

    record Traded(IslandId vessel, String name, long volume) {
        public Traded {
            Objects.requireNonNull(vessel, "vessel");
            Objects.requireNonNull(name, "name");
        }
    }

    List<Traded> mostTraded(int limit);
}
