package com.uxplima.uxmskyblock.core.application.backup;

import java.util.List;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.backup.BackupCatalogRecord;
import com.uxplima.uxmskyblock.core.domain.backup.BackupLifecycleState;
import com.uxplima.uxmskyblock.core.domain.backup.BackupSetId;
import org.jspecify.annotations.Nullable;

public interface BackupCatalogPort {

    void save(BackupCatalogRecord record);

    Optional<BackupCatalogRecord> findById(BackupSetId id);

    List<BackupCatalogRecord> findByRoot(String rootTypeId, String rootKey);

    void updateState(BackupSetId id, BackupLifecycleState state, @Nullable String failureReason);
}
