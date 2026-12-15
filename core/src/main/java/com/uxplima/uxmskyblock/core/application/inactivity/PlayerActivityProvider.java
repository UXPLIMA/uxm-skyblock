package com.uxplima.uxmskyblock.core.application.inactivity;

import java.time.Instant;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;

public interface PlayerActivityProvider {

    Optional<Instant> getLastActive(PlayerUuid playerUuid, ProfileId profileId);
}
