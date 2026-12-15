package com.uxplima.uxmskyblock.core.domain.alliance;

import java.time.Instant;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;

public record IslandAllianceInvite(
        AllianceInviteId id,
        IslandId senderIslandId,
        IslandId targetIslandId,
        ProfileId senderProfileId,
        Instant createdAt,
        Instant expiresAt) {

    public IslandAllianceInvite {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(senderIslandId, "senderIslandId must not be null");
        Objects.requireNonNull(targetIslandId, "targetIslandId must not be null");
        Objects.requireNonNull(senderProfileId, "senderProfileId must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        if (senderIslandId.equals(targetIslandId)) {
            throw new IllegalArgumentException("An island cannot invite itself to an alliance: " + senderIslandId);
        }
    }

    public boolean isExpired(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return now.isAfter(expiresAt);
    }
}
