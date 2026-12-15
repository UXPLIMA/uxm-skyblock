package com.uxplima.uxmskyblock.core.application.snapshot;

import com.uxplima.uxmskyblock.core.domain.dimension.DimensionId;
import com.uxplima.uxmskyblock.core.domain.gamemode.PrimaryGameplayRootRef;

public interface WorldDimensionSnapshotPort {

    byte[] captureWorldDimension(PrimaryGameplayRootRef rootRef, DimensionId dimensionId);

    void restoreWorldDimension(PrimaryGameplayRootRef rootRef, DimensionId dimensionId, byte[] dimensionPayload);

    default void restoreEntities(PrimaryGameplayRootRef rootRef, DimensionId dimensionId, byte[] dimensionPayload) {}
}
