package com.uxplima.uxmskyblock.core.application.backup;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.application.snapshot.RootRelationalSnapshotPort;
import com.uxplima.uxmskyblock.core.application.snapshot.WorldDimensionSnapshotPort;
import com.uxplima.uxmskyblock.core.domain.backup.BackupArtifact;
import com.uxplima.uxmskyblock.core.domain.backup.BackupCatalogRecord;
import com.uxplima.uxmskyblock.core.domain.backup.BackupLifecycleState;
import com.uxplima.uxmskyblock.core.domain.backup.BackupManifest;
import com.uxplima.uxmskyblock.core.domain.backup.BackupSetId;
import com.uxplima.uxmskyblock.core.domain.backup.BackupType;
import com.uxplima.uxmskyblock.core.domain.dimension.DimensionId;
import com.uxplima.uxmskyblock.core.domain.gamemode.GameModeInstanceId;
import com.uxplima.uxmskyblock.core.domain.gamemode.PrimaryGameplayRootRef;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.storage.StorageBucket;

public final class IslandBackupService {

    public static final String RELATIONAL_ARTIFACT = "relational.json";

    private static final Map<DimensionId, String> WORLD_ARTIFACTS = Map.of(
            DimensionId.OVERWORLD, "world-overworld.dat",
            DimensionId.THE_NETHER, "world-nether.dat",
            DimensionId.THE_END, "world-end.dat");

    public sealed interface BackupOutcome {

        record Success(BackupSetId backupSetId, int artifacts) implements BackupOutcome {}

        record Partial(BackupSetId backupSetId) implements BackupOutcome {}

        record Failure(String reason) implements BackupOutcome {}
    }

    private final BackupService backupService;
    private final RootRelationalSnapshotPort relationalSnapshotPort;
    private final WorldDimensionSnapshotPort worldDimensionSnapshotPort;
    private final String pluginVersion;

    public IslandBackupService(
            BackupService backupService,
            RootRelationalSnapshotPort relationalSnapshotPort,
            WorldDimensionSnapshotPort worldDimensionSnapshotPort,
            String pluginVersion) {
        this.backupService = Objects.requireNonNull(backupService, "backupService must not be null");
        this.relationalSnapshotPort =
                Objects.requireNonNull(relationalSnapshotPort, "relationalSnapshotPort must not be null");
        this.worldDimensionSnapshotPort =
                Objects.requireNonNull(worldDimensionSnapshotPort, "worldDimensionSnapshotPort must not be null");
        this.pluginVersion = Objects.requireNonNull(pluginVersion, "pluginVersion must not be null");
    }

    private @org.jspecify.annotations.Nullable CaptureQuiesce quiesce;
    private Duration quiesceBound = Duration.ofSeconds(30);

    public void quiesceWith(CaptureQuiesce quiesce, Duration bound) {
        this.quiesce = Objects.requireNonNull(quiesce, "quiesce must not be null");
        if (bound.isNegative() || bound.isZero()) {
            throw new IllegalArgumentException("The quiesce bound must be positive: " + bound);
        }
        this.quiesceBound = bound;
    }

    public static String prefixFor(BackupSetId backupSetId) {
        return "backups/" + backupSetId;
    }

    public BackupOutcome backupIsland(IslandId islandId, StorageBucket bucket, List<DimensionId> dimensions) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(bucket, "bucket must not be null");
        Objects.requireNonNull(dimensions, "dimensions must not be null");

        BackupSetId backupSetId = BackupSetId.random();
        Instant now = Instant.now();
        String rootKey = islandId.value().toString();
        PrimaryGameplayRootRef rootRef =
                new PrimaryGameplayRootRef(GameModeInstanceId.fromString(rootKey), rootKey, "ISLAND", now);

        Map<String, byte[]> payloads = new LinkedHashMap<>();
        CaptureQuiesce holding = this.quiesce;
        CaptureQuiesce.Window window = holding != null ? holding.enter(islandId, quiesceBound) : null;
        try {
            payloads.put(RELATIONAL_ARTIFACT, relationalSnapshotPort.captureRelationalSnapshot(rootRef, 1L));
            for (DimensionId dimension : dimensions) {
                String filename = WORLD_ARTIFACTS.get(dimension);
                if (filename == null) {
                    continue;
                }
                payloads.put(filename, worldDimensionSnapshotPort.captureWorldDimension(rootRef, dimension));
            }
        } catch (RuntimeException capture) {
            return new BackupOutcome.Failure("Capture failed: " + capture.getMessage());
        } finally {
            if (window != null) {
                window.close();
            }
        }

        Map<String, BackupArtifact> artifacts = new LinkedHashMap<>();
        for (Map.Entry<String, byte[]> entry : payloads.entrySet()) {
            artifacts.put(
                    entry.getKey(),
                    new BackupArtifact(
                            entry.getKey(), entry.getValue().length, BackupService.computeSha256(entry.getValue())));
        }

        BackupManifest manifest = new BackupManifest(
                backupSetId,
                BackupType.ROOT_BACKUP,
                "ISLAND",
                rootKey,
                now,
                1L,
                1L,
                1,
                pluginVersion,
                artifacts,
                holding != null ? "QUIESCED" : "CONSISTENT");

        BackupCatalogRecord record = new BackupCatalogRecord(
                backupSetId,
                BackupType.ROOT_BACKUP,
                "ISLAND",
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
            return new BackupOutcome.Success(backupSetId, artifacts.size());
        }
        return backupService.isPartial(backupSetId)
                ? new BackupOutcome.Partial(backupSetId)
                : new BackupOutcome.Failure("Publication failed; the catalog record says why");
    }
}
