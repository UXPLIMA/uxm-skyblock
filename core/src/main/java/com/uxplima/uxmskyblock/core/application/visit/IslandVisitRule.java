package com.uxplima.uxmskyblock.core.application.visit;

import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandFlags;
import org.jspecify.annotations.Nullable;

public final class IslandVisitRule {

    public sealed interface Decision {

        record Allowed() implements Decision {}

        record Banned() implements Decision {}

        record Locked() implements Decision {}

        record ClosedToVisitors() implements Decision {}
    }

    private IslandVisitRule() {}

    public static Decision decide(
            Island island, @Nullable ProfileId visitorProfileId, boolean banned, boolean privilegedAlly) {
        Objects.requireNonNull(island, "island must not be null");

        boolean member = visitorProfileId != null && island.isMember(visitorProfileId);
        if (member) {
            return new Decision.Allowed();
        }
        if (banned) {
            return new Decision.Banned();
        }
        if (privilegedAlly) {
            return new Decision.Allowed();
        }
        if (island.flags().isEnabled(IslandFlags.LOCKED)) {
            return new Decision.Locked();
        }
        if (!island.flags().isEnabled(IslandFlags.VISITOR_ACCESS)) {
            return new Decision.ClosedToVisitors();
        }
        return new Decision.Allowed();
    }
}
