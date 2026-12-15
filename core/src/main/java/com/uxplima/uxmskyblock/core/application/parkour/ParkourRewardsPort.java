package com.uxplima.uxmskyblock.core.application.parkour;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public interface ParkourRewardsPort {

    boolean claim(IslandId course, PlayerUuid runner, String list, long now, long paidBefore);
}
