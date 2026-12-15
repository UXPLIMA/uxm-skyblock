package com.uxplima.uxmskyblock.core.application.vault;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.inventory.PlayerStateWrite;
import com.uxplima.uxmskyblock.core.domain.vault.EscrowTransferRecord;
import com.uxplima.uxmskyblock.core.domain.vault.EscrowTransferState;
import com.uxplima.uxmskyblock.core.domain.vault.VaultAuditLogEntry;
import com.uxplima.uxmskyblock.core.domain.vault.VaultEditSession;
import com.uxplima.uxmskyblock.core.domain.vault.VaultPage;
import com.uxplima.uxmskyblock.core.domain.vault.VaultSessionId;
import org.jspecify.annotations.Nullable;

public interface IslandVaultStoragePort {

    Optional<VaultPage> findPage(IslandId islandId, int page);

    List<VaultPage> findAllPages(IslandId islandId);

    VaultPage createPage(IslandId islandId, int page, byte[] initialContentsNbt, String createdBy);

    Optional<VaultEditSession> acquireEditSession(IslandId islandId, int page, UUID playerUuid, Duration leaseDuration);

    Optional<VaultEditSession> findSession(VaultSessionId sessionId);

    boolean commitEditSession(
            VaultSessionId sessionId, byte[] newContentsNbt, String modifiedBy, @Nullable PlayerStateWrite playerState);

    boolean abortEditSession(VaultSessionId sessionId);

    void recordEscrowTransfer(EscrowTransferRecord transfer);

    void updateEscrowTransferState(UUID transferId, EscrowTransferState state);

    List<EscrowTransferRecord> findEscrowTransfers(VaultSessionId sessionId);

    void appendAuditLog(VaultAuditLogEntry logEntry);

    void appendAuditLogs(List<VaultAuditLogEntry> entries);

    List<VaultAuditLogEntry> findRecentAuditLogs(IslandId islandId, int limit);

    int trimAuditLogs(int keepPerPage);

    List<VaultEditSession> findExpiredActiveSessions();
}
