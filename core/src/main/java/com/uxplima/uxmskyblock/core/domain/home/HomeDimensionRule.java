package com.uxplima.uxmskyblock.core.domain.home;

import java.util.Objects;

public record HomeDimensionRule(boolean allowed, boolean onIslandOnly, String permission) {

    public HomeDimensionRule {
        Objects.requireNonNull(permission, "permission must not be null");
        permission = permission.trim();
    }

    public static HomeDimensionRule onIsland() {
        return new HomeDimensionRule(true, true, "");
    }
}
