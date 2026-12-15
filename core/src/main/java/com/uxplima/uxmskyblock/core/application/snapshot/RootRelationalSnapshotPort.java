package com.uxplima.uxmskyblock.core.application.snapshot;

import com.uxplima.uxmskyblock.core.domain.gamemode.PrimaryGameplayRootRef;
import com.uxplima.uxmskyblock.core.domain.snapshot.RestoreMode;

public interface RootRelationalSnapshotPort {

    byte[] captureRelationalSnapshot(PrimaryGameplayRootRef rootRef, long revision);

    void restoreRelationalSnapshot(PrimaryGameplayRootRef rootRef, byte[] snapshotPayload, RestoreMode mode);
}
