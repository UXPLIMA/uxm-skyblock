package com.uxplima.uxmskyblock.core.application.lifecycle;

import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.lifecycle.LifecycleEffect;

public interface LifecycleOwedEffectsPort {

    void owe(PlayerUuid playerUuid, Set<LifecycleEffect> effects);

    Set<LifecycleEffect> owed(PlayerUuid playerUuid);

    void settle(PlayerUuid playerUuid, Set<LifecycleEffect> paid);
}
