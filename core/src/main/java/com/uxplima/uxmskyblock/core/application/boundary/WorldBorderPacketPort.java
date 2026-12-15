package com.uxplima.uxmskyblock.core.application.boundary;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public interface WorldBorderPacketPort {

    void sendWorldBorder(
            PlayerUuid playerUuid,
            int centerX,
            int centerZ,
            double radius,
            double oldRadius,
            long transitionDurationMs);

    void resetWorldBorder(PlayerUuid playerUuid);
}
