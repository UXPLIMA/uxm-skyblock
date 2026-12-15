package com.uxplima.uxmskyblock.core.application.trade;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationJournalOutcome;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationJournalState;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationOperationId;
import com.uxplima.uxmskyblock.core.domain.inventory.ParticipantApplyState;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import org.jspecify.annotations.Nullable;

public interface TradeJournalPort {

    String OPERATION_TYPE = "PLAYER_TRADE";

    record Holder(PlayerUuid player, ProfileId profile, long sessionEpoch) {
        public Holder {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(profile, "profile");
        }
    }

    @SuppressWarnings("ArrayRecordComponent")
    record Side(
            Holder holder,
            long expectedVersion,
            String beforeFingerprint,
            String afterFingerprint,
            byte[] beforeInventory) {
        public Side {
            Objects.requireNonNull(holder, "holder");
            Objects.requireNonNull(beforeFingerprint, "beforeFingerprint");
            Objects.requireNonNull(afterFingerprint, "afterFingerprint");
            beforeInventory =
                    Arrays.copyOf(Objects.requireNonNull(beforeInventory, "beforeInventory"), beforeInventory.length);
        }

        @Override
        public byte[] beforeInventory() {
            return Arrays.copyOf(beforeInventory, beforeInventory.length);
        }
    }

    @SuppressWarnings("ArrayRecordComponent")
    record Outcome(Holder holder, long expectedVersion, byte[] inventory) {
        public Outcome {
            Objects.requireNonNull(holder, "holder");
            inventory = Arrays.copyOf(Objects.requireNonNull(inventory, "inventory"), inventory.length);
        }

        @Override
        public byte[] inventory() {
            return Arrays.copyOf(inventory, inventory.length);
        }
    }

    @SuppressWarnings("ArrayRecordComponent")
    record Participant(
            int index,
            ProfileId profile,
            long expectedVersion,
            String beforeFingerprint,
            String afterFingerprint,
            ParticipantApplyState applyState,
            byte[] beforeInventory) {
        public Participant {
            Objects.requireNonNull(profile, "profile");
            Objects.requireNonNull(beforeFingerprint, "beforeFingerprint");
            Objects.requireNonNull(afterFingerprint, "afterFingerprint");
            Objects.requireNonNull(applyState, "applyState");
            beforeInventory =
                    Arrays.copyOf(Objects.requireNonNull(beforeInventory, "beforeInventory"), beforeInventory.length);
        }

        @Override
        public byte[] beforeInventory() {
            return Arrays.copyOf(beforeInventory, beforeInventory.length);
        }
    }

    InventoryMutationJournalOutcome recordIntent(
            InventoryMutationOperationId operationId,
            ServerNodeId node,
            List<Side> sides,
            String payload,
            Duration expiry);

    InventoryMutationJournalOutcome markApplied(InventoryMutationOperationId operationId, int index);

    InventoryMutationJournalOutcome commit(
            InventoryMutationOperationId operationId, ServerNodeId node, List<Outcome> sides);

    InventoryMutationJournalOutcome abort(
            InventoryMutationOperationId operationId, ServerNodeId node, List<Holder> holders);

    List<InventoryMutationOperationId> findOpenTrades(ProfileId profile);

    List<Participant> participants(InventoryMutationOperationId operationId);

    Optional<InventoryMutationJournalState> state(InventoryMutationOperationId operationId);

    InventoryMutationJournalOutcome settleSide(
            InventoryMutationOperationId operationId,
            int index,
            ServerNodeId node,
            Holder holder,
            byte @Nullable [] restore,
            long restoreOver,
            boolean closeTrade);

    InventoryMutationJournalOutcome settleTrade(
            InventoryMutationOperationId operationId,
            ServerNodeId node,
            Holder holder,
            InventoryMutationJournalState settledAs);
}
