package com.uxplima.uxmskyblock.core.application.economy;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public interface ExternalWalletPort {

    boolean hasFunds(PlayerUuid playerUuid, long amountMinorUnits);

    boolean withdraw(PlayerUuid playerUuid, long amountMinorUnits);

    boolean deposit(PlayerUuid playerUuid, long amountMinorUnits);
}
