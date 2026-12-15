package com.uxplima.uxmskyblock.core.application.inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryFingerprint;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationJournalOutcome;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationJournalState;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationOperationId;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationParticipantRecord;
import com.uxplima.uxmskyblock.core.domain.inventory.ProfileInventoryRecord;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public final class InventoryJournalRecovery {

    public enum Settlement {
        ABORTED,
        ROLLED_FORWARD,
        QUARANTINED,
        REFUSED
    }

    public record Settled(InventoryMutationOperationId operationId, Settlement settlement) {
        public Settled {
            Objects.requireNonNull(operationId, "operationId");
            Objects.requireNonNull(settlement, "settlement");
        }
    }

    private final InventoryMutationJournalPort journal;
    private final ProfileInventoryCheckpointPort inventories;

    public InventoryJournalRecovery(InventoryMutationJournalPort journal, ProfileInventoryCheckpointPort inventories) {
        this.journal = Objects.requireNonNull(journal, "journal");
        this.inventories = Objects.requireNonNull(inventories, "inventories");
    }

    public List<Settled> recover(PlayerUuid playerUuid, ProfileId profileId, ServerNodeId nodeId, long sessionEpoch) {
        Objects.requireNonNull(playerUuid, "playerUuid");
        Objects.requireNonNull(profileId, "profileId");
        Objects.requireNonNull(nodeId, "nodeId");
        List<InventoryMutationOperationId> open = journal.findOpenIntents(profileId);
        if (open.isEmpty()) {
            return List.of();
        }
        String durable = InventoryFingerprint.of(inventories
                .loadInventory(profileId)
                .map(ProfileInventoryRecord::inventoryNbt)
                .orElse(null));
        List<Settled> settled = new ArrayList<>(open.size());
        for (InventoryMutationOperationId operation : open) {
            Optional<InventoryMutationParticipantRecord> participant = journal.loadParticipant(operation, 0);
            Settlement settlement;
            InventoryMutationJournalOutcome outcome;
            if (participant.isPresent() && durable.equals(participant.get().beforeFingerprint())) {
                settlement = Settlement.ABORTED;
                outcome = journal.abortIntent(playerUuid, profileId, nodeId, sessionEpoch, operation);
            } else if (participant.isPresent()
                    && durable.equals(participant.get().afterFingerprint())) {
                settlement = Settlement.ROLLED_FORWARD;
                outcome = journal.settleOpenIntent(
                        playerUuid,
                        profileId,
                        nodeId,
                        sessionEpoch,
                        operation,
                        InventoryMutationJournalState.COMMITTED);
            } else {
                settlement = Settlement.QUARANTINED;
                outcome = journal.settleOpenIntent(
                        playerUuid,
                        profileId,
                        nodeId,
                        sessionEpoch,
                        operation,
                        InventoryMutationJournalState.RECOVERY_REQUIRED);
            }
            settled.add(new Settled(operation, outcome.isSuccess() ? settlement : Settlement.REFUSED));
        }
        return List.copyOf(settled);
    }
}
