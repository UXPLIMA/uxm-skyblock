package com.uxplima.uxmskyblock.core.domain.island;

public enum EconomicState {
    NORMAL,

    BANKRUPTCY_GRACE,

    BANKRUPTCY_LOCKED;

    public boolean canTransitionTo(EconomicState target) {
        if (this == target) {
            return true;
        }
        if (this == NORMAL && target == BANKRUPTCY_LOCKED) {
            return false;
        }
        return true;
    }
}
