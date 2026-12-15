package com.uxplima.uxmskyblock.core.application.inventory;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.inventory.CarriedParts;
import com.uxplima.uxmskyblock.core.domain.inventory.ProfileInventoryRecord;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public interface CarriedStatePort {

    Optional<String> carriedGroup(ProfileId profileId);

    String carryFirst(ProfileId profileId, String group);

    Crossed cross(Crossing crossing);

    record Crossing(
            PlayerUuid playerUuid,
            ProfileId profileId,
            ServerNodeId node,
            long epoch,
            String from,
            String to,
            ProfileInventoryRecord leaving,
            List<String> leavingAdvancements,
            CarriedParts parts) {

        public Crossing {
            Objects.requireNonNull(playerUuid, "playerUuid");
            Objects.requireNonNull(profileId, "profileId");
            Objects.requireNonNull(node, "node");
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(to, "to");
            Objects.requireNonNull(leaving, "leaving");
            Objects.requireNonNull(parts, "parts");
            leavingAdvancements = List.copyOf(leavingAdvancements);
            if (!leaving.profileId().equals(profileId)) {
                throw new IllegalArgumentException("The state of " + leaving.profileId() + " is not " + profileId);
            }
            if (from.equals(to)) {
                throw new IllegalArgumentException("A crossing goes from one group to another, not to " + to);
            }
        }
    }

    sealed interface Crossed {

        record Done(ProfileInventoryRecord carried, List<String> advancements) implements Crossed {
            public Done {
                Objects.requireNonNull(carried, "carried");
                advancements = List.copyOf(advancements);
            }
        }

        record Refused(String why) implements Crossed {
            public Refused {
                Objects.requireNonNull(why, "why");
            }
        }
    }
}
