package com.uxplima.uxmskyblock.core.domain.bank;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public record BankTransaction(
        UUID transactionId,
        UUID operationId,
        IslandId islandId,
        UUID actorUuid,
        String currencyId,
        int currencyScale,
        long deltaAmountMinorUnits,
        long resultingBalanceMinorUnits,
        String reason,
        Instant createdAt) {

    public BankTransaction {
        Objects.requireNonNull(transactionId, "transactionId");
        Objects.requireNonNull(operationId, "operationId");
        Objects.requireNonNull(islandId, "islandId");
        Objects.requireNonNull(actorUuid, "actorUuid");
        Objects.requireNonNull(currencyId, "currencyId");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(createdAt, "createdAt");
    }
}
