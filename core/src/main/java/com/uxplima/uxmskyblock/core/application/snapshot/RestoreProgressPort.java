package com.uxplima.uxmskyblock.core.application.snapshot;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.backup.BackupSetId;
import com.uxplima.uxmskyblock.core.domain.snapshot.RestoreMode;
import org.jspecify.annotations.Nullable;

public interface RestoreProgressPort {

    record RestoreOperation(
            UUID restoreId, String islandId, BackupSetId snapshotId, String sourcePrefix, RestoreMode mode) {
        public RestoreOperation {
            Objects.requireNonNull(restoreId, "restoreId must not be null");
            Objects.requireNonNull(islandId, "islandId must not be null");
            Objects.requireNonNull(snapshotId, "snapshotId must not be null");
            Objects.requireNonNull(sourcePrefix, "sourcePrefix must not be null");
            Objects.requireNonNull(mode, "mode must not be null");
        }
    }

    enum OperationState {
        APPLYING_WORLD,
        COMMITTED,
        FAILED
    }

    void begin(RestoreOperation operation);

    void intend(UUID restoreId, String unitId, String sourceChecksum);

    void verified(UUID restoreId, String unitId);

    Set<String> verifiedUnits(UUID restoreId);

    void finish(UUID restoreId, OperationState state, @Nullable String failureReason);

    List<RestoreOperation> unfinished();
}
