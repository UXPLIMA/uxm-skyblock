package com.uxplima.uxmskyblock.core.domain.island;

public enum AdministrativeState {
    NORMAL,

    FROZEN;

    public boolean isFrozen() {
        return this == FROZEN;
    }
}
