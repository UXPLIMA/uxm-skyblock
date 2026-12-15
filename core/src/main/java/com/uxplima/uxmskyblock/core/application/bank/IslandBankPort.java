package com.uxplima.uxmskyblock.core.application.bank;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.bank.BankTransaction;
import com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome;
import com.uxplima.uxmskyblock.core.domain.bank.IslandBank;
import com.uxplima.uxmskyblock.core.domain.event.StagedOutboxEvent;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import org.jspecify.annotations.Nullable;

public interface IslandBankPort {

    Optional<IslandBank> findBankByIslandId(IslandId islandId);

    IslandBank createBank(IslandId islandId);

    BankTransactionOutcome executeTransaction(
            IslandId islandId,
            UUID actorUuid,
            String currencyId,
            int currencyScale,
            long deltaAmountMinorUnits,
            String reason,
            String currentNode,
            long expectedEpoch,
            long expectedVersion,
            UUID operationId,
            String idempotencyKey);

    default BankTransactionOutcome executeTransaction(
            IslandId islandId,
            UUID actorUuid,
            String currencyId,
            int currencyScale,
            long deltaAmountMinorUnits,
            String reason,
            String currentNode,
            long expectedEpoch,
            long expectedVersion,
            UUID operationId,
            String idempotencyKey,
            @Nullable StagedOutboxEvent outboxEvent) {
        return executeTransaction(
                islandId,
                actorUuid,
                currencyId,
                currencyScale,
                deltaAmountMinorUnits,
                reason,
                currentNode,
                expectedEpoch,
                expectedVersion,
                operationId,
                idempotencyKey);
    }

    default BankTransactionOutcome executeTransaction(
            IslandId islandId,
            UUID actorUuid,
            String currencyId,
            int currencyScale,
            long deltaAmountMinorUnits,
            String reason,
            String currentNode,
            long expectedEpoch,
            long expectedVersion,
            UUID operationId,
            String idempotencyKey,
            String operationScope,
            @Nullable StagedOutboxEvent outboxEvent) {
        return executeTransaction(
                islandId,
                actorUuid,
                currencyId,
                currencyScale,
                deltaAmountMinorUnits,
                reason,
                currentNode,
                expectedEpoch,
                expectedVersion,
                operationId,
                idempotencyKey,
                outboxEvent);
    }

    List<BankTransaction> getTransactionHistory(IslandId islandId, int limit);

    default int purgeSettledOperationsBefore(java.time.Instant before) {
        return 0;
    }
}
