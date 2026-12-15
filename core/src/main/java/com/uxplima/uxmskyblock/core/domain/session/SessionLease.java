package com.uxplima.uxmskyblock.core.domain.session;

import java.time.Duration;

public final class SessionLease {

    public static final Duration ACTIVE = Duration.ofSeconds(15);

    public static final Duration HANDOFF = Duration.ofSeconds(30);

    public static final Duration SAFETY_MARGIN = Duration.ofSeconds(3);

    private SessionLease() {}

    public static Duration locallyHeld() {
        return ACTIVE.minus(SAFETY_MARGIN);
    }
}
