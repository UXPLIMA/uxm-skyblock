package com.uxplima.uxmskyblock.core.domain.bank;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public record IslandBank(
        IslandId islandId,
        long primaryBalanceMinorUnits,
        long crystalsBalance,
        long expBalance,
        long version,
        Instant updatedAt,
        Map<String, Long> held) {

    public IslandBank {
        Objects.requireNonNull(islandId, "islandId");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (primaryBalanceMinorUnits < 0) {
            throw new IllegalArgumentException(
                    "primaryBalanceMinorUnits cannot be negative: " + primaryBalanceMinorUnits);
        }
        if (crystalsBalance < 0) {
            throw new IllegalArgumentException("crystalsBalance cannot be negative: " + crystalsBalance);
        }
        if (expBalance < 0) {
            throw new IllegalArgumentException("expBalance cannot be negative: " + expBalance);
        }
        if (version < 1) {
            throw new IllegalArgumentException("version must be at least 1: " + version);
        }
        held = Map.copyOf(Objects.requireNonNull(held, "held"));
        held.forEach((currency, balance) -> {
            if (balance < 0) {
                throw new IllegalArgumentException(currency + " cannot be negative: " + balance);
            }
        });
    }

    public IslandBank(
            IslandId islandId,
            long primaryBalanceMinorUnits,
            long crystalsBalance,
            long expBalance,
            long version,
            Instant updatedAt) {
        this(islandId, primaryBalanceMinorUnits, crystalsBalance, expBalance, version, updatedAt, Map.of());
    }

    public long heldOf(String currency) {
        return held.getOrDefault(Objects.requireNonNull(currency, "currency"), 0L);
    }

    public static IslandBank initial(IslandId islandId) {
        return new IslandBank(islandId, 0L, 0L, 0L, 1L, Instant.now());
    }
}
