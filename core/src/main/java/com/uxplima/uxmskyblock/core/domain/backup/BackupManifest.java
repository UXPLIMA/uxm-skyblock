package com.uxplima.uxmskyblock.core.domain.backup;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

public record BackupManifest(
        BackupSetId backupSetId,
        BackupType backupType,
        @Nullable String rootTypeId,
        @Nullable String rootKey,
        Instant createdAt,
        long authorityEpoch,
        long dbVersion,
        int schemaVersion,
        String pluginVersion,
        Map<String, BackupArtifact> artifacts,
        String consistencyResult) {

    public BackupManifest {
        Objects.requireNonNull(backupSetId, "backupSetId");
        Objects.requireNonNull(backupType, "backupType");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(pluginVersion, "pluginVersion");
        Objects.requireNonNull(consistencyResult, "consistencyResult");
        artifacts = (artifacts == null) ? Map.of() : Map.copyOf(artifacts);
    }

    public Optional<BackupArtifact> getArtifact(String filename) {
        return Optional.ofNullable(artifacts.get(filename));
    }

    public boolean matchesChecksum(String filename, String actualSha256) {
        BackupArtifact artifact = artifacts.get(filename);
        if (artifact == null || actualSha256 == null) {
            return false;
        }
        return artifact.sha256Checksum().equalsIgnoreCase(actualSha256.trim());
    }
}
