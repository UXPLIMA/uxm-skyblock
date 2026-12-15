package com.uxplima.uxmskyblock.core.domain.vault;

public enum EscrowTransferState {
    INTENT,
    APPLYING,
    APPLIED,
    COMMITTED,
    ABORTED,
    RECOVERY_REQUIRED
}
