package com.uxplima.uxmskyblock.core.application.backup;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.application.storage.ObjectStoragePort;
import com.uxplima.uxmskyblock.core.domain.backup.BackupArtifact;
import com.uxplima.uxmskyblock.core.domain.backup.BackupCatalogRecord;
import com.uxplima.uxmskyblock.core.domain.backup.BackupLifecycleState;
import com.uxplima.uxmskyblock.core.domain.backup.BackupManifest;
import com.uxplima.uxmskyblock.core.domain.backup.BackupSetId;
import com.uxplima.uxmskyblock.core.domain.backup.BackupType;
import com.uxplima.uxmskyblock.core.domain.backup.DatabaseBackupDialect;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.storage.StorageBucket;
import org.jspecify.annotations.Nullable;

public final class DatabaseDisasterBackupService {

    public static final String DATABASE_ARTIFACT = "database.sql";

    public sealed interface Outcome {

        record Success(BackupSetId backupSetId, DatabaseBackupDialect dialect, long bytes) implements Outcome {}

        record Partial(BackupSetId backupSetId) implements Outcome {}

        record Failure(String reason) implements Outcome {
            public Failure {
                Objects.requireNonNull(reason, "reason must not be null");
            }
        }
    }

    public static final Duration DEFAULT_CHALLENGE_TTL = Duration.ofSeconds(60);

    private record Pending(BackupSetId backupSetId, String code, Instant expiresAt) {}

    private final BackupService backupService;
    private final DatabaseBackupPort databaseBackupPort;
    private final String pluginVersion;
    private final Clock clock;
    private final Duration challengeTtl;
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<ProfileId, Pending> pending = new ConcurrentHashMap<>();

    public DatabaseDisasterBackupService(
            BackupService backupService, DatabaseBackupPort databaseBackupPort, String pluginVersion) {
        this(backupService, databaseBackupPort, pluginVersion, Clock.systemUTC(), DEFAULT_CHALLENGE_TTL);
    }

    public DatabaseDisasterBackupService(
            BackupService backupService,
            DatabaseBackupPort databaseBackupPort,
            String pluginVersion,
            Clock clock,
            Duration challengeTtl) {
        this.backupService = Objects.requireNonNull(backupService, "backupService must not be null");
        this.databaseBackupPort = Objects.requireNonNull(databaseBackupPort, "databaseBackupPort must not be null");
        this.pluginVersion = Objects.requireNonNull(pluginVersion, "pluginVersion must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.challengeTtl = Objects.requireNonNull(challengeTtl, "challengeTtl must not be null");
    }

    public Outcome backupDatabase(StorageBucket bucket) {
        Objects.requireNonNull(bucket, "bucket must not be null");

        BackupSetId backupSetId = BackupSetId.random();
        Instant now = Instant.now();

        DatabaseBackupDialect dialect;
        byte[] dump;
        try {
            dialect = databaseBackupPort.liveDialect();
            dump = databaseBackupPort.captureDatabaseBackup(dialect);
        } catch (RuntimeException capture) {
            return new Outcome.Failure("Capture failed: " + capture.getMessage());
        }

        Map<String, byte[]> payloads = new LinkedHashMap<>();
        payloads.put(DATABASE_ARTIFACT, dump);

        Map<String, BackupArtifact> artifacts = new LinkedHashMap<>();
        artifacts.put(
                DATABASE_ARTIFACT,
                new BackupArtifact(DATABASE_ARTIFACT, dump.length, BackupService.computeSha256(dump)));

        String rootKey = dialect.name();
        BackupManifest manifest = new BackupManifest(
                backupSetId,
                BackupType.DATABASE_DISASTER_BACKUP,
                "DATABASE",
                rootKey,
                now,
                1L,
                1L,
                1,
                pluginVersion,
                artifacts,
                "CONSISTENT");

        BackupCatalogRecord record = new BackupCatalogRecord(
                backupSetId,
                BackupType.DATABASE_DISASTER_BACKUP,
                "DATABASE",
                rootKey,
                BackupLifecycleState.PLANNED,
                1L,
                1L,
                1,
                pluginVersion,
                null,
                now,
                null,
                now);

        boolean published = backupService.publishBackup(bucket, prefixFor(backupSetId), record, manifest, payloads);
        if (published) {
            return new Outcome.Success(backupSetId, dialect, dump.length);
        }
        return backupService.isPartial(backupSetId)
                ? new Outcome.Partial(backupSetId)
                : new Outcome.Failure("Publication failed; the catalog record says why");
    }

    public sealed interface RestoreOutcome {

        record CodeIssued(String code, Instant expiresAt) implements RestoreOutcome {}

        record Restored(BackupSetId backupSetId, long bytes) implements RestoreOutcome {}

        record Refused(String reason) implements RestoreOutcome {
            public Refused {
                Objects.requireNonNull(reason, "reason must not be null");
            }
        }
    }

    public RestoreOutcome requestRestore(ProfileId requester, BackupSetId backupSetId) {
        Objects.requireNonNull(requester, "requester must not be null");
        Objects.requireNonNull(backupSetId, "backupSetId must not be null");

        String code = String.format(Locale.ROOT, "%04d", secureRandom.nextInt(10000));
        Instant expiresAt = clock.instant().plus(challengeTtl);
        pending.put(requester, new Pending(backupSetId, code, expiresAt));
        return new RestoreOutcome.CodeIssued(code, expiresAt);
    }

    public void cancelRestore(ProfileId requester) {
        Objects.requireNonNull(requester, "requester must not be null");
        pending.remove(requester);
    }

    public RestoreOutcome restoreDatabase(
            StorageBucket bucket, BackupSetId backupSetId, ProfileId requester, @Nullable String code) {
        Objects.requireNonNull(bucket, "bucket must not be null");
        Objects.requireNonNull(backupSetId, "backupSetId must not be null");
        Objects.requireNonNull(requester, "requester must not be null");

        Pending held = pending.get(requester);
        if (held == null) {
            return new RestoreOutcome.Refused("No restore was asked for");
        }
        if (clock.instant().isAfter(held.expiresAt())) {
            pending.remove(requester);
            return new RestoreOutcome.Refused("The code ran out");
        }
        if (!held.backupSetId().equals(backupSetId) || !held.code().equals(code == null ? "" : code.trim())) {
            return new RestoreOutcome.Refused("That is not the code for that backup");
        }
        pending.remove(requester);

        String prefix = prefixFor(backupSetId);
        Optional<BackupManifest> optManifest = backupService.loadManifest(bucket, prefix);
        if (optManifest.isEmpty()) {
            return new RestoreOutcome.Refused("No manifest for backup " + backupSetId);
        }
        BackupManifest manifest = optManifest.get();
        if (manifest.backupType() != BackupType.DATABASE_DISASTER_BACKUP) {
            return new RestoreOutcome.Refused("Backup " + backupSetId + " is not a whole database backup");
        }

        if (!markerIsThere(bucket, prefix)) {
            return new RestoreOutcome.Refused("Backup " + backupSetId + " never finished publishing");
        }

        BackupArtifact expected = manifest.artifacts().get(DATABASE_ARTIFACT);
        if (expected == null) {
            return new RestoreOutcome.Refused("The manifest names no database artifact");
        }
        Optional<byte[]> optDump = read(bucket, prefix + "/" + DATABASE_ARTIFACT);
        if (optDump.isEmpty()) {
            return new RestoreOutcome.Refused("The database artifact is not in storage");
        }
        byte[] dump = optDump.get();
        if (!BackupService.computeSha256(dump).equalsIgnoreCase(expected.sha256Checksum())) {
            return new RestoreOutcome.Refused("The database artifact does not match its checksum");
        }

        DatabaseBackupDialect live = databaseBackupPort.liveDialect();
        if (!live.name().equals(manifest.rootKey())) {
            return new RestoreOutcome.Refused(
                    "That backup came out of a " + manifest.rootKey() + " database and this one is " + live);
        }

        try {
            databaseBackupPort.restoreDatabaseBackup(dump, live, true);
        } catch (RuntimeException failed) {
            return new RestoreOutcome.Refused("The restore failed: " + failed.getMessage());
        }
        return new RestoreOutcome.Restored(backupSetId, dump.length);
    }

    private boolean markerIsThere(StorageBucket bucket, String prefix) {
        String key = prefix + "/" + BackupService.AVAILABILITY_MARKER_FILE_NAME;
        for (ObjectStoragePort destination : backupService.storageDestinations()) {
            if (destination.exists(bucket, key)) {
                return true;
            }
        }
        return false;
    }

    private Optional<byte[]> read(StorageBucket bucket, String key) {
        for (ObjectStoragePort destination : backupService.storageDestinations()) {
            Optional<byte[]> found = destination.getObject(bucket, key);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    public static String prefixFor(BackupSetId backupSetId) {
        Objects.requireNonNull(backupSetId, "backupSetId must not be null");
        return "database/" + backupSetId;
    }
}
