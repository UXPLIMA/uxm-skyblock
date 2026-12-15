package com.uxplima.uxmskyblock.core.application.inventory;

import java.util.OptionalLong;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.inventory.ProfileInventoryMutationOutcome;
import com.uxplima.uxmskyblock.core.domain.inventory.ProfileInventoryRecord;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public interface ProfileHandoffFinalizationPort {

    ProfileInventoryMutationOutcome finalizeHandoffFlush(
            PlayerUuid playerUuid,
            ProfileId profileId,
            ServerNodeId currentNode,
            long expectedEpoch,
            long expectedVersion,
            ProfileInventoryRecord state);

    OptionalLong loadLastDurableInventoryVersion(PlayerUuid playerUuid);
}
