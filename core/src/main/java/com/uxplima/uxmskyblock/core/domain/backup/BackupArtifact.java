package com.uxplima.uxmskyblock.core.domain.backup;

import java.util.Objects;

public record BackupArtifact(String filename, long sizeBytes, String sha256Checksum) {

    public BackupArtifact {
        Objects.requireNonNull(filename, "filename");
        Objects.requireNonNull(sha256Checksum, "sha256Checksum");
        if (sizeBytes < 0) {
            throw new IllegalArgumentException("sizeBytes cannot be negative: " + sizeBytes);
        }
    }
}
