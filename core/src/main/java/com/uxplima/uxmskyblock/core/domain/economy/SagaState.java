package com.uxplima.uxmskyblock.core.domain.economy;

public enum SagaState {
    STARTED,
    WALLET_DEBITED,
    CREDITING_WALLET,
    COMMITTED,
    COMPENSATING,
    REFUNDING_WALLET,
    ROLLED_BACK,
    FAILED
}
