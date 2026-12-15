package com.uxplima.uxmskyblock.core.application.backup;

import com.uxplima.uxmskyblock.core.domain.backup.DatabaseBackupDialect;

public interface DatabaseBackupPort {

    byte[] captureDatabaseBackup(DatabaseBackupDialect dialect);

    DatabaseBackupDialect liveDialect();

    void restoreDatabaseBackup(byte[] backupArtifact, DatabaseBackupDialect dialect, boolean disasterRecoveryConfirmed);
}
