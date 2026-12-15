package com.uxplima.uxmskyblock.core.domain.inventory;

public enum InventoryMutationJournalState {
    INTENT,
    APPLYING,
    APPLIED,
    COMMITTED,
    ABORTED,
    RECOVERY_REQUIRED
}
