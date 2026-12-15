package com.uxplima.uxmskyblock.core.application.tradewinds;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public interface MarketPricesPort {

    record Pressure(String portId, String item, double pressure, Instant at, long version) {
        public Pressure {
            Objects.requireNonNull(portId, "portId must not be null");
            Objects.requireNonNull(item, "item must not be null");
            Objects.requireNonNull(at, "at must not be null");
            if (version < 0) {
                throw new IllegalArgumentException("a version is not below 0: " + version);
            }
        }
    }

    Optional<Pressure> find(String portId, String item);

    List<Pressure> findAll();

    boolean keep(Pressure next);

    MarketPricesPort NONE = new MarketPricesPort() {
        @Override
        public Optional<Pressure> find(String portId, String item) {
            return Optional.empty();
        }

        @Override
        public List<Pressure> findAll() {
            return List.of();
        }

        @Override
        public boolean keep(Pressure next) {
            return false;
        }
    };
}
