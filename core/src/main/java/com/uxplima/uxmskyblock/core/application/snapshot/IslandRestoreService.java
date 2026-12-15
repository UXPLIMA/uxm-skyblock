package com.uxplima.uxmskyblock.core.application.snapshot;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.application.backup.BackupCatalogPort;
import com.uxplima.uxmskyblock.core.application.backup.BackupService;
import com.uxplima.uxmskyblock.core.application.freeze.IslandAdminFreezeService;
import com.uxplima.uxmskyblock.core.application.storage.ObjectStoragePort;
import com.uxplima.uxmskyblock.core.domain.backup.BackupArtifact;
import com.uxplima.uxmskyblock.core.domain.backup.BackupManifest;
import com.uxplima.uxmskyblock.core.domain.backup.BackupSetId;
import com.uxplima.uxmskyblock.core.domain.backup.BackupType;
import com.uxplima.uxmskyblock.core.domain.dimension.DimensionId;
import com.uxplima.uxmskyblock.core.domain.gamemode.PrimaryGameplayRootRef;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.snapshot.RestoreMode;
import com.uxplima.uxmskyblock.core.domain.storage.StorageBucket;
import org.jspecify.annotations.Nullable;

public final class IslandRestoreService {

    private final BackupCatalogPort catalogPort;
    private final ObjectStoragePort objectStoragePort;
    private final RootRelationalSnapshotPort relationalSnapshotPort;
    private final WorldDimensionSnapshotPort worldDimensionSnapshotPort;
    private @Nullable IslandAdminFreezeService quarantine;
    private @Nullable RestoreProgressPort progress;

    public static final String QUARANTINE_REASON = "protection.quarantine_restoring";

    private static final String QUARANTINE_ACTOR = "restore";

    private static final Logger LOGGER = Logger.getLogger(IslandRestoreService.class.getName());

    public sealed interface RestoreOutcome {
        record Success(BackupSetId backupSetId, int artifactsRestored) implements RestoreOutcome {}

        record Failure(String reason) implements RestoreOutcome {}
    }

    public IslandRestoreService(
            BackupCatalogPort catalogPort,
            ObjectStoragePort objectStoragePort,
            RootRelationalSnapshotPort relationalSnapshotPort,
            WorldDimensionSnapshotPort worldDimensionSnapshotPort) {
        this.catalogPort = Objects.requireNonNull(catalogPort, "catalogPort must not be null");
        this.objectStoragePort = Objects.requireNonNull(objectStoragePort, "objectStoragePort must not be null");
        this.relationalSnapshotPort =
                Objects.requireNonNull(relationalSnapshotPort, "relationalSnapshotPort must not be null");
        this.worldDimensionSnapshotPort =
                Objects.requireNonNull(worldDimensionSnapshotPort, "worldDimensionSnapshotPort must not be null");
    }

    public RestoreOutcome executeRestore(
            BackupManifest manifest, StorageBucket bucket, String rootPrefix, boolean disasterRecoveryConfirmed) {
        return executeRestore(manifest, bucket, rootPrefix, disasterRecoveryConfirmed, RestoreMode.safeDefault());
    }

    public RestoreOutcome executeRestore(
            BackupManifest manifest,
            StorageBucket bucket,
            String rootPrefix,
            boolean disasterRecoveryConfirmed,
            RestoreMode mode) {
        Objects.requireNonNull(mode, "mode must not be null");

        Objects.requireNonNull(manifest, "manifest must not be null");
        Objects.requireNonNull(bucket, "bucket must not be null");
        Objects.requireNonNull(rootPrefix, "rootPrefix must not be null");

        if (manifest.backupType() == BackupType.DATABASE_DISASTER_BACKUP) {
            return new RestoreOutcome.Failure("A whole database backup is never restored through an island restore");
        }

        String normalizedPrefix =
                rootPrefix.endsWith("/") ? rootPrefix.substring(0, rootPrefix.length() - 1) : rootPrefix;
        return restore(manifest, bucket, normalizedPrefix, mode, UUID.randomUUID(), Set.of(), false);
    }

    public List<RestoreOutcome> resumeUnfinished(
            StorageBucket bucket,
            java.util.function.BiFunction<StorageBucket, String, Optional<BackupManifest>> manifests) {
        Objects.requireNonNull(bucket, "bucket must not be null");
        Objects.requireNonNull(manifests, "manifests must not be null");
        RestoreProgressPort port = this.progress;
        if (port == null) {
            return List.of();
        }
        List<RestoreOutcome> outcomes = new ArrayList<>();
        for (RestoreProgressPort.RestoreOperation operation : port.unfinished()) {
            Optional<BackupManifest> manifest = manifests.apply(bucket, operation.sourcePrefix());
            if (manifest.isEmpty()) {
                port.finish(
                        operation.restoreId(),
                        RestoreProgressPort.OperationState.FAILED,
                        "The backup set it was reading is gone");
                LOGGER.severe(() -> "Restore " + operation.restoreId() + " of island " + operation.islandId()
                        + " was interrupted and its backup set is gone. The island stays frozen.");
                outcomes.add(new RestoreOutcome.Failure("The backup set an interrupted restore was reading is gone"));
                continue;
            }
            outcomes.add(restore(
                    manifest.get(),
                    bucket,
                    operation.sourcePrefix(),
                    operation.mode(),
                    operation.restoreId(),
                    port.verifiedUnits(operation.restoreId()),
                    true));
        }
        return outcomes;
    }

    public void recordProgressIn(@Nullable RestoreProgressPort progressPort) {
        this.progress = progressPort;
    }

    private RestoreOutcome restore(
            BackupManifest manifest,
            StorageBucket bucket,
            String normalizedPrefix,
            RestoreMode mode,
            UUID restoreId,
            Set<String> alreadyBack,
            boolean resuming) {
        String markerKey = normalizedPrefix + "/" + BackupService.AVAILABILITY_MARKER_FILE_NAME;
        if (!objectStoragePort.exists(bucket, markerKey)) {
            return new RestoreOutcome.Failure("Backup set missing AVAILABLE.marker - restore candidate disqualified");
        }

        int restoredCount = 0;
        PrimaryGameplayRootRef rootRef = new PrimaryGameplayRootRef(
                com.uxplima.uxmskyblock.core.domain.gamemode.GameModeInstanceId.fromString(
                        manifest.rootKey() != null
                                ? manifest.rootKey()
                                : manifest.backupSetId().toString()),
                manifest.rootKey() != null
                        ? manifest.rootKey()
                        : manifest.backupSetId().toString(),
                manifest.rootTypeId() != null ? manifest.rootTypeId() : "ISLAND",
                manifest.createdAt() != null ? manifest.createdAt() : java.time.Instant.now());

        List<Map.Entry<String, byte[]>> verified = new ArrayList<>();
        for (Map.Entry<String, BackupArtifact> entry : new java.util.TreeMap<>(manifest.artifacts()).entrySet()) {
            String filename = entry.getKey();
            BackupArtifact expected = entry.getValue();
            String artifactKey = normalizedPrefix + "/" + filename;

            Optional<byte[]> optBytes = objectStoragePort.getObject(bucket, artifactKey);
            if (optBytes.isEmpty()) {
                return new RestoreOutcome.Failure("Missing required artifact from storage: " + filename);
            }

            byte[] data = optBytes.get();
            String computedSha256 = computeSha256(data);
            if (!computedSha256.equalsIgnoreCase(expected.sha256Checksum())) {
                return new RestoreOutcome.Failure(
                        "Cryptographic checksum mismatch for artifact " + filename + ". Aborting restore pipeline.");
            }
            verified.add(Map.entry(filename, data));
        }

        verified.sort(java.util.Comparator.comparing(entry -> isRelational(entry.getKey())));

        @Nullable IslandId quarantined = enterQuarantine(rootRef.rootId(), resuming);
        RestoreProgressPort port = this.progress;
        if (port != null && !resuming) {
            port.begin(new RestoreProgressPort.RestoreOperation(
                    restoreId, rootRef.rootId(), manifest.backupSetId(), normalizedPrefix, mode));
        }
        try {
            for (Map.Entry<String, byte[]> entry : verified) {
                String filename = entry.getKey();
                byte[] data = entry.getValue();
                boolean relational = isRelational(filename);
                boolean worldUnit = !relational
                        && (filename.contains("world") || filename.endsWith(".dat") || filename.endsWith(".zst"));
                if ((relational && !mode.restoresRelationalState()) || (!relational && !worldUnit)) {
                    continue;
                }
                String unit = unitIdOf(filename);
                if (alreadyBack.contains(unit)) {
                    restoredCount++;
                    continue;
                }
                if (port != null) {
                    port.intend(restoreId, unit, computeSha256(data));
                }
                if (relational) {
                    relationalSnapshotPort.restoreRelationalSnapshot(rootRef, data, mode);
                } else {
                    DimensionId dimId = filename.contains("nether")
                            ? DimensionId.THE_NETHER
                            : (filename.contains("end") ? DimensionId.THE_END : DimensionId.OVERWORLD);
                    worldDimensionSnapshotPort.restoreWorldDimension(rootRef, dimId, data);
                    if (mode.restoresEntities()) {
                        worldDimensionSnapshotPort.restoreEntities(rootRef, dimId, data);
                    }
                }
                if (port != null) {
                    port.verified(restoreId, unit);
                }
                restoredCount++;
            }
            if (port != null) {
                port.finish(restoreId, RestoreProgressPort.OperationState.COMMITTED, null);
            }
        } catch (RuntimeException failed) {
            if (port != null) {
                port.finish(restoreId, RestoreProgressPort.OperationState.FAILED, reasonOf(failed));
            }
            throw failed;
        } finally {
            leaveQuarantine(quarantined);
        }

        return new RestoreOutcome.Success(manifest.backupSetId(), restoredCount);
    }

    public void quarantineWith(@Nullable IslandAdminFreezeService freezeService) {
        this.quarantine = freezeService;
    }

    private @Nullable IslandId enterQuarantine(String rootKey, boolean resuming) {
        IslandAdminFreezeService freezeService = this.quarantine;
        if (freezeService == null) {
            return null;
        }
        IslandId islandId;
        try {
            islandId = IslandId.fromString(rootKey);
        } catch (IllegalArgumentException notAnIsland) {
            return null;
        }
        if (freezeService.isFrozen(islandId)) {
            boolean ours = resuming
                    && freezeService
                            .getFreezeRecord(islandId)
                            .map(record -> QUARANTINE_REASON.equals(record.freezeReason()))
                            .orElse(false);
            return ours ? islandId : null;
        }
        try {
            freezeService.freezeIsland(islandId, QUARANTINE_REASON, QUARANTINE_ACTOR);
            return islandId;
        } catch (IllegalArgumentException | IllegalStateException nothingToFreeze) {
            return null;
        }
    }

    private void leaveQuarantine(@Nullable IslandId islandId) {
        IslandAdminFreezeService freezeService = this.quarantine;
        if (islandId == null || freezeService == null) {
            return;
        }
        try {
            freezeService.unfreezeIsland(islandId, QUARANTINE_ACTOR);
        } catch (RuntimeException e) {
            LOGGER.log(
                    Level.WARNING, "Island " + islandId + " was restored and is still frozen. Unfreeze it by hand.", e);
        }
    }

    private static boolean isRelational(String filename) {
        return filename.contains("relational") || filename.endsWith(".sql") || filename.endsWith(".json");
    }

    private static String unitIdOf(String filename) {
        return filename.length() <= 64 ? filename : computeSha256(filename.getBytes(StandardCharsets.UTF_8));
    }

    private static String reasonOf(RuntimeException failed) {
        String reason = String.valueOf(failed.getMessage());
        return reason.length() <= 255 ? reason : reason.substring(0, 255);
    }

    public BackupCatalogPort catalogPort() {
        return catalogPort;
    }

    private static String computeSha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data);
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
