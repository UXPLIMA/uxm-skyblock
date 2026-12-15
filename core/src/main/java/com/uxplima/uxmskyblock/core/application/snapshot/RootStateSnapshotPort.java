package com.uxplima.uxmskyblock.core.application.snapshot;

import com.uxplima.uxmskyblock.core.domain.gamemode.PrimaryGameplayRootRef;

public interface RootStateSnapshotPort {

    byte[] captureRootState(PrimaryGameplayRootRef rootRef, long revision);

    void restoreRootState(PrimaryGameplayRootRef rootRef, byte[] statePayload);
}
