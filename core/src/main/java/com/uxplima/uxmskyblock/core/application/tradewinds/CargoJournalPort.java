package com.uxplima.uxmskyblock.core.application.tradewinds;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.application.trade.TradeJournalPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationJournalOutcome;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationJournalState;
import com.uxplima.uxmskyblock.core.domain.inventory.InventoryMutationOperationId;
import com.uxplima.uxmskyblock.core.domain.inventory.ParticipantApplyState;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import org.jspecify.annotations.Nullable;

public interface CargoJournalPort {

    String OPERATION_TYPE = "VESSEL_TRANSFER";

    String LEASE_PROVIDER = "uxm:tradewinds";

    record Hold(IslandId vessel, long leaseEpoch) {
        public Hold {
            Objects.requireNonNull(vessel, "vessel");
        }
    }

    @SuppressWarnings("ArrayRecordComponent")
    record Move(
            TradeJournalPort.Holder player,
            long playerVersion,
            byte[] playerBefore,
            byte[] playerAfter,
            Hold hold,
            long cargoVersion,
            byte[] cargoBefore,
            byte[] cargoAfter) {
        public Move {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(hold, "hold");
            playerBefore = Arrays.copyOf(Objects.requireNonNull(playerBefore, "playerBefore"), playerBefore.length);
            playerAfter = Arrays.copyOf(Objects.requireNonNull(playerAfter, "playerAfter"), playerAfter.length);
            cargoBefore = Arrays.copyOf(Objects.requireNonNull(cargoBefore, "cargoBefore"), cargoBefore.length);
            cargoAfter = Arrays.copyOf(Objects.requireNonNull(cargoAfter, "cargoAfter"), cargoAfter.length);
        }

        @Override
        public byte[] playerBefore() {
            return Arrays.copyOf(playerBefore, playerBefore.length);
        }

        @Override
        public byte[] playerAfter() {
            return Arrays.copyOf(playerAfter, playerAfter.length);
        }

        @Override
        public byte[] cargoBefore() {
            return Arrays.copyOf(cargoBefore, cargoBefore.length);
        }

        @Override
        public byte[] cargoAfter() {
            return Arrays.copyOf(cargoAfter, cargoAfter.length);
        }
    }

    @SuppressWarnings("ArrayRecordComponent")
    record PlayerSide(
            ProfileId profile,
            String beforeFingerprint,
            String afterFingerprint,
            ParticipantApplyState applyState,
            byte[] beforeInventory) {
        public PlayerSide {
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
            InventoryMutationOperationId operationId, ServerNodeId node, Move move, Duration expiry);

    InventoryMutationJournalOutcome markApplied(InventoryMutationOperationId operationId, int index);

    InventoryMutationJournalOutcome commit(InventoryMutationOperationId operationId, ServerNodeId node, Move move);

    InventoryMutationJournalOutcome abort(
            InventoryMutationOperationId operationId, ServerNodeId node, TradeJournalPort.Holder player);

    List<InventoryMutationOperationId> findOpenMoves(ProfileId profile);

    Optional<PlayerSide> playerSide(InventoryMutationOperationId operationId);

    Optional<InventoryMutationJournalState> state(InventoryMutationOperationId operationId);

    InventoryMutationJournalOutcome settle(
            InventoryMutationOperationId operationId,
            ServerNodeId node,
            TradeJournalPort.Holder player,
            byte @Nullable [] restore,
            long restoreOver,
            InventoryMutationJournalState settledAs);
}
