package com.uxplima.uxmskyblock.core.application.vault;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;

import com.uxplima.uxmskyblock.core.application.upgrade.IslandUpgradeService;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.inventory.PlayerStateWrite;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandPermission;
import com.uxplima.uxmskyblock.core.domain.island.IslandRole;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeDefinition;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeTier;
import com.uxplima.uxmskyblock.core.domain.vault.DualSlotRecoveryAction;
import com.uxplima.uxmskyblock.core.domain.vault.EscrowTransferRecord;
import com.uxplima.uxmskyblock.core.domain.vault.EscrowTransferState;
import com.uxplima.uxmskyblock.core.domain.vault.StaleVaultSessionException;
import com.uxplima.uxmskyblock.core.domain.vault.TransferSourceType;
import com.uxplima.uxmskyblock.core.domain.vault.VaultAuditLogEntry;
import com.uxplima.uxmskyblock.core.domain.vault.VaultEditSession;
import com.uxplima.uxmskyblock.core.domain.vault.VaultPage;
import com.uxplima.uxmskyblock.core.domain.vault.VaultPageBusyException;
import com.uxplima.uxmskyblock.core.domain.vault.VaultPageLimitExceededException;
import com.uxplima.uxmskyblock.core.domain.vault.VaultPermissionDeniedException;
import com.uxplima.uxmskyblock.core.domain.vault.VaultSessionId;
import org.jspecify.annotations.Nullable;

public final class IslandVaultService {

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(IslandVaultService.class.getName());

    public static final int DEFAULT_BASE_PAGES = 1;
    public static final int DEFAULT_MAX_PAGES = 10;
    public static final Duration DEFAULT_LEASE_DURATION = Duration.ofSeconds(60);

    public static final int DEFAULT_AUDIT_RETENTION_PER_PAGE = 50;

    private final IslandVaultStoragePort storagePort;
    private final @Nullable IslandUpgradeService upgradeService;
    private final int basePages;
    private final int maxPages;
    private final Duration defaultLeaseDuration;
    private final int auditRetentionPerPage;

    public IslandVaultService(
            IslandVaultStoragePort storagePort,
            @Nullable IslandUpgradeService upgradeService,
            int basePages,
            int maxPages,
            Duration defaultLeaseDuration,
            int auditRetentionPerPage) {
        this.storagePort = Objects.requireNonNull(storagePort, "storagePort must not be null");
        this.upgradeService = upgradeService;
        if (basePages < 1) {
            throw new IllegalArgumentException("basePages must be >= 1: " + basePages);
        }
        if (maxPages < basePages) {
            throw new IllegalArgumentException("maxPages must be >= basePages: " + maxPages);
        }
        this.basePages = basePages;
        this.maxPages = maxPages;
        this.defaultLeaseDuration =
                Objects.requireNonNull(defaultLeaseDuration, "defaultLeaseDuration must not be null");
        if (auditRetentionPerPage < 1) {
            throw new IllegalArgumentException("auditRetentionPerPage must be >= 1: " + auditRetentionPerPage);
        }
        this.auditRetentionPerPage = auditRetentionPerPage;
    }

    public IslandVaultService(
            IslandVaultStoragePort storagePort,
            @Nullable IslandUpgradeService upgradeService,
            int basePages,
            int maxPages,
            Duration defaultLeaseDuration) {
        this(storagePort, upgradeService, basePages, maxPages, defaultLeaseDuration, DEFAULT_AUDIT_RETENTION_PER_PAGE);
    }

    public IslandVaultService(IslandVaultStoragePort storagePort, @Nullable IslandUpgradeService upgradeService) {
        this(storagePort, upgradeService, DEFAULT_BASE_PAGES, DEFAULT_MAX_PAGES, DEFAULT_LEASE_DURATION);
    }

    public int auditRetentionPerPage() {
        return auditRetentionPerPage;
    }

    public int getMaxAllowedPages(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        if (upgradeService == null) {
            return basePages;
        }

        int tier = upgradeService.getCurrentTier(islandId, UpgradeId.VAULT_PAGES);
        if (tier <= 0) {
            return basePages;
        }

        Optional<UpgradeDefinition> defOpt = upgradeService.getDefinition(UpgradeId.VAULT_PAGES);
        if (defOpt.isPresent()) {
            Optional<UpgradeTier> tierOpt = defOpt.get().getTier(tier);
            if (tierOpt.isPresent()) {
                Double limitProp = tierOpt.get().properties().get("limit");
                if (limitProp == null) {
                    limitProp = tierOpt.get().properties().get("pages");
                }
                if (limitProp != null) {
                    return Math.min(limitProp.intValue(), maxPages);
                }
            }
        }

        return Math.min(basePages + tier, maxPages);
    }

    public record VaultOpenResult(VaultPage page, VaultEditSession session) {}

    public VaultOpenResult openVaultPage(
            Island island,
            ProfileId actorProfileId,
            IslandRole role,
            int page,
            UUID playerUuid,
            Duration leaseDuration) {
        Objects.requireNonNull(island, "island must not be null");
        Objects.requireNonNull(actorProfileId, "actorProfileId must not be null");
        Objects.requireNonNull(role, "role must not be null");
        Objects.requireNonNull(playerUuid, "playerUuid must not be null");
        Duration duration = (leaseDuration != null) ? leaseDuration : defaultLeaseDuration;

        if (!role.hasPermission(IslandPermission.VAULT_VIEW)) {
            throw new VaultPermissionDeniedException(island.id(), actorProfileId, IslandPermission.VAULT_VIEW);
        }

        int maxAllowed = getMaxAllowedPages(island.id());
        if (page < 1 || page > maxAllowed) {
            throw new VaultPageLimitExceededException(island.id(), page, maxAllowed);
        }

        if (storagePort.findPage(island.id(), page).isEmpty()) {
            var unused = storagePort.createPage(island.id(), page, new byte[0], actorProfileId.toString());
        }

        Optional<VaultEditSession> sessionOpt = storagePort.acquireEditSession(island.id(), page, playerUuid, duration);
        if (sessionOpt.isEmpty()) {
            throw busy(island, page, playerUuid, duration);
        }

        VaultPage vaultPage = storagePort
                .findPage(island.id(), page)
                .orElseThrow(() -> new IllegalStateException(
                        "The vault page " + page + " of island " + island.id() + " was leased and is not there"));

        return new VaultOpenResult(vaultPage, sessionOpt.get());
    }

    private VaultPageBusyException busy(Island island, int page, UUID playerUuid, Duration duration) {
        Optional<VaultEditSession> currentActive = storagePort
                .findPage(island.id(), page)
                .map(VaultPage::activeSessionId)
                .flatMap(sessionId -> sessionId == null ? Optional.empty() : storagePort.findSession(sessionId));
        UUID activeEditor = currentActive.map(VaultEditSession::playerUuid).orElse(playerUuid);
        Instant expiresAt = currentActive
                .map(VaultEditSession::expiresAt)
                .orElseGet(() -> Instant.now().plus(duration));
        return new VaultPageBusyException(island.id(), page, activeEditor, expiresAt);
    }

    public EscrowTransferRecord stageTransferIntent(
            VaultSessionId sessionId,
            TransferSourceType source,
            TransferSourceType destination,
            int sourceSlot,
            int destinationSlot,
            String sourceBeforeFingerprint,
            String sourceAfterFingerprint,
            String destinationBeforeFingerprint,
            String destinationAfterFingerprint,
            long sourceExpectedVersion,
            long destinationExpectedVersion,
            long sourceContainerVersion,
            long destinationContainerVersion,
            byte[] serializedItemNbt,
            int quantity) {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(source, "source must not be null");
        Objects.requireNonNull(destination, "destination must not be null");
        Objects.requireNonNull(sourceBeforeFingerprint, "sourceBeforeFingerprint must not be null");
        Objects.requireNonNull(sourceAfterFingerprint, "sourceAfterFingerprint must not be null");
        Objects.requireNonNull(destinationBeforeFingerprint, "destinationBeforeFingerprint must not be null");
        Objects.requireNonNull(destinationAfterFingerprint, "destinationAfterFingerprint must not be null");
        Objects.requireNonNull(serializedItemNbt, "serializedItemNbt must not be null");

        Instant now = Instant.now();
        EscrowTransferRecord record = new EscrowTransferRecord(
                UUID.randomUUID(),
                sessionId,
                source,
                destination,
                sourceSlot,
                destinationSlot,
                sourceBeforeFingerprint,
                sourceAfterFingerprint,
                destinationBeforeFingerprint,
                destinationAfterFingerprint,
                sourceExpectedVersion,
                destinationExpectedVersion,
                sourceContainerVersion,
                destinationContainerVersion,
                serializedItemNbt,
                quantity,
                EscrowTransferState.INTENT,
                now,
                now);

        storagePort.recordEscrowTransfer(record);
        return record;
    }

    public void markTransferApplied(UUID transferId) {
        Objects.requireNonNull(transferId, "transferId must not be null");
        storagePort.updateEscrowTransferState(transferId, EscrowTransferState.APPLIED);
    }

    public void commitVaultPage(
            VaultSessionId sessionId,
            byte[] newContentsNbt,
            String modifiedBy,
            @Nullable PlayerStateWrite playerState,
            List<VaultAuditLogEntry> auditLogs) {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        Objects.requireNonNull(newContentsNbt, "newContentsNbt must not be null");
        Objects.requireNonNull(modifiedBy, "modifiedBy must not be null");

        boolean committed = storagePort.commitEditSession(sessionId, newContentsNbt, modifiedBy, playerState);
        if (!committed) {
            throw new StaleVaultSessionException("Vault edit session " + sessionId
                    + " expired or was concurrently modified. Transaction rolled back.");
        }

        if (auditLogs != null && !auditLogs.isEmpty()) {
            storagePort.appendAuditLogs(auditLogs);
        }
    }

    public boolean abortVaultPage(VaultSessionId sessionId) {
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        return storagePort.abortEditSession(sessionId);
    }

    public int closeExpiredSessions() {
        int closed = 0;
        for (VaultEditSession session : storagePort.findExpiredActiveSessions()) {
            try {
                if (storagePort.abortEditSession(session.sessionId())) {
                    closed++;
                }
            } catch (RuntimeException e) {
                LOGGER.log(
                        Level.WARNING,
                        e,
                        () -> "Closing the expired vault session " + session.sessionId() + " failed. The rest are "
                                + "still tried.");
            }
        }
        if (closed > 0) {
            int total = closed;
            LOGGER.fine(() -> "Closed " + total + " vault sessions whose lease had run out.");
        }
        return closed;
    }

    public DualSlotRecoveryAction evaluateDualSlotRecovery(
            EscrowTransferRecord transfer, String observedSourceFingerprint, String observedDestFingerprint) {
        Objects.requireNonNull(transfer, "transfer must not be null");
        Objects.requireNonNull(observedSourceFingerprint, "observedSourceFingerprint must not be null");
        Objects.requireNonNull(observedDestFingerprint, "observedDestFingerprint must not be null");

        SlotState sourceState = classifySlotState(
                observedSourceFingerprint, transfer.sourceBeforeFingerprint(), transfer.sourceAfterFingerprint());

        SlotState destState = classifySlotState(
                observedDestFingerprint,
                transfer.destinationBeforeFingerprint(),
                transfer.destinationAfterFingerprint());

        if (sourceState == SlotState.UNKNOWN || destState == SlotState.UNKNOWN) {
            return DualSlotRecoveryAction.RECOVERY_REQUIRED;
        }

        if (sourceState == SlotState.BEFORE && destState == SlotState.BEFORE) {
            return DualSlotRecoveryAction.ABORT;
        }

        if (sourceState == SlotState.AFTER && destState == SlotState.AFTER) {
            return DualSlotRecoveryAction.CONDITIONAL_ROLLBACK;
        }

        if (sourceState == SlotState.BEFORE && destState == SlotState.AFTER) {
            return DualSlotRecoveryAction.RECOVERY_REQUIRED;
        }

        if (sourceState == SlotState.AFTER && destState == SlotState.BEFORE) {
            return DualSlotRecoveryAction.CONDITIONAL_ROLLBACK;
        }

        return DualSlotRecoveryAction.RECOVERY_REQUIRED;
    }

    private enum SlotState {
        BEFORE,
        AFTER,
        UNKNOWN
    }

    private SlotState classifySlotState(String observed, String beforeFp, String afterFp) {
        if (observed.equals(beforeFp)) {
            return SlotState.BEFORE;
        }
        if (observed.equals(afterFp)) {
            return SlotState.AFTER;
        }
        return SlotState.UNKNOWN;
    }

    public List<VaultAuditLogEntry> getRecentAuditLogs(IslandId islandId, int limit) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        int boundedLimit = Math.clamp(limit, 1, auditRetentionPerPage);
        return storagePort.findRecentAuditLogs(islandId, boundedLimit);
    }

    public int trimAuditLogs() {
        return storagePort.trimAuditLogs(auditRetentionPerPage);
    }
}
