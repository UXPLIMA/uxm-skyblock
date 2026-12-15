package com.uxplima.uxmskyblock.core.application.inventory;

import java.time.Duration;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationJournalOutcome;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationJournalRecord;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationOperationId;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationParticipantRecord;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public interface InventoryMutationJournalPort {

    InventoryMutationJournalOutcome recordIntent(
            PlayerUuid playerUuid,
            ProfileId profileId,
            ServerNodeId nodeId,
            long sessionEpoch,
            long expectedVersion,
            InventoryMutationOperationId operationId,
            String operationType,
            String beforeFingerprint,
            String afterFingerprint,
            String payload,
            Duration expiryDuration);

    InventoryMutationJournalOutcome commitMutation(
            PlayerUuid playerUuid,
            ProfileId profileId,
            ServerNodeId nodeId,
            long sessionEpoch,
            long expectedVersion,
            InventoryMutationOperationId operationId,
            byte[] updatedInventoryNbt);

    InventoryMutationJournalOutcome abortIntent(
            PlayerUuid playerUuid,
            ProfileId profileId,
            ServerNodeId nodeId,
            long sessionEpoch,
            InventoryMutationOperationId operationId);

    Optional<InventoryMutationJournalRecord> loadJournal(InventoryMutationOperationId operationId);

    Optional<InventoryMutationParticipantRecord> loadParticipant(
            InventoryMutationOperationId operationId, int participantIndex);

    java.util.List<InventoryMutationOperationId> findOpenIntents(ProfileId profileId);

    InventoryMutationJournalOutcome settleOpenIntent(
            PlayerUuid playerUuid,
            ProfileId profileId,
            ServerNodeId nodeId,
            long sessionEpoch,
            InventoryMutationOperationId operationId,
            com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationJournalState settledAs);

    int purgeSettledBefore(java.time.Instant before);
}
