package com.uxplima.uxmskyblock.core.application.access;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.access.CurrentNodeProcessIdentity;
import com.uxplima.uxmskyblock.core.domain.access.GrantId;
import com.uxplima.uxmskyblock.core.domain.access.GrantState;
import com.uxplima.uxmskyblock.core.domain.access.RulesetAccessViolationException;
import com.uxplima.uxmskyblock.core.domain.access.TemporaryAccessGrant;
import com.uxplima.uxmskyblock.core.domain.access.TemporaryAccessGrantNotFoundException;
import com.uxplima.uxmskyblock.core.domain.access.TemporaryAccessInvalidAnchorException;
import com.uxplima.uxmskyblock.core.domain.access.TerminationPolicy;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.permission.PermissionKey;
import com.uxplima.uxmskyblock.core.domain.permission.StandardPermissions;
import com.uxplima.uxmskyblock.core.domain.profile.ProfileType;
import com.uxplima.uxmskyblock.core.domain.session.PlayerSessionRecord;
import com.uxplima.uxmskyblock.core.domain.social.SocialSubjectRef;
import org.jspecify.annotations.Nullable;

public final class TemporaryAccessService {

    public static final Set<PermissionKey> ECONOMIC_PERMISSIONS = Set.of(
            StandardPermissions.BANK_DEPOSIT, StandardPermissions.BANK_WITHDRAW, StandardPermissions.SHOP_ACCESS);

    public static final Duration DEFAULT_GRANT_LOOKUP_TTL = Duration.ofSeconds(30);

    private final TemporaryAccessStoragePort storagePort;
    private final Duration grantLookupTtl;

    private final java.util.concurrent.ConcurrentMap<String, List<TemporaryAccessGrant>> grantsByRoot =
            new java.util.concurrent.ConcurrentHashMap<>();

    private final java.util.concurrent.ConcurrentMap<String, Instant> rootReadAt =
            new java.util.concurrent.ConcurrentHashMap<>();

    public TemporaryAccessService(TemporaryAccessStoragePort storagePort) {
        this(storagePort, DEFAULT_GRANT_LOOKUP_TTL);
    }

    public TemporaryAccessService(TemporaryAccessStoragePort storagePort, Duration grantLookupTtl) {
        this.storagePort = Objects.requireNonNull(storagePort, "storagePort must not be null");
        this.grantLookupTtl = Objects.requireNonNull(grantLookupTtl, "grantLookupTtl must not be null");
        if (grantLookupTtl.isNegative()) {
            throw new IllegalArgumentException("grantLookupTtl must not be negative: " + grantLookupTtl);
        }
    }

    private static String rootKey(String targetRootTypeId, String targetRootKey) {
        return targetRootTypeId + '\u001f' + targetRootKey;
    }

    private List<TemporaryAccessGrant> activeGrantsOn(String targetRootTypeId, String targetRootKey, Instant now) {
        String key = rootKey(targetRootTypeId, targetRootKey);
        Instant readAt = rootReadAt.get(key);
        List<TemporaryAccessGrant> cached = grantsByRoot.get(key);
        if (cached != null && readAt != null && readAt.plus(grantLookupTtl).isAfter(now)) {
            return cached;
        }
        List<TemporaryAccessGrant> fresh = List.copyOf(storagePort.findActiveByRoot(targetRootTypeId, targetRootKey));
        grantsByRoot.put(key, fresh);
        rootReadAt.put(key, now);
        return fresh;
    }

    private void forgetRoot(String targetRootTypeId, String targetRootKey) {
        String key = rootKey(targetRootTypeId, targetRootKey);
        grantsByRoot.remove(key);
        rootReadAt.remove(key);
    }

    public int rootsHeldInMemory() {
        return grantsByRoot.size();
    }

    public void forgetIsland(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        forgetRoot(SocialSubjectRef.ISLAND_TYPE, islandId.value().toString());
    }

    public TemporaryAccessGrant issueGrant(
            String instanceId,
            String targetRootTypeId,
            String targetRootKey,
            ProfileId granteeProfileId,
            PlayerUuid granteePlayerUuid,
            ProfileType granteeProfileType,
            ProfileId grantedByProfileId,
            TerminationPolicy terminationPolicy,
            @Nullable PlayerUuid anchorPlayerUuid,
            @Nullable Long anchorSessionEpoch,
            @Nullable String anchorNodeId,
            @Nullable String anchorProcessGenerationId,
            Set<PermissionKey> permissions,
            @Nullable Instant expiresAt) {
        Objects.requireNonNull(granteeProfileId, "granteeProfileId");
        Objects.requireNonNull(granteePlayerUuid, "granteePlayerUuid");
        Objects.requireNonNull(granteeProfileType, "granteeProfileType");
        Objects.requireNonNull(grantedByProfileId, "grantedByProfileId");
        Objects.requireNonNull(terminationPolicy, "terminationPolicy");
        Objects.requireNonNull(permissions, "permissions");

        if (granteeProfileId.equals(grantedByProfileId)) {
            throw new IllegalArgumentException("Cannot grant temporary access to oneself: " + granteeProfileId);
        }

        if (granteeProfileType == ProfileType.IRONMAN) {
            for (PermissionKey key : permissions) {
                if (ECONOMIC_PERMISSIONS.contains(key)) {
                    throw new RulesetAccessViolationException(
                            "Ironman ruleset boundary forbids economic temporary access permissions: "
                                    + key.qualifiedName());
                }
            }
        }

        if (terminationPolicy == TerminationPolicy.UNTIL_SESSION_END) {
            if (anchorPlayerUuid == null || !granteePlayerUuid.equals(anchorPlayerUuid)) {
                throw new TemporaryAccessInvalidAnchorException(
                        "anchor_player_uuid must belong to grantee_profile_id: expected=" + granteePlayerUuid
                                + ", actual=" + anchorPlayerUuid);
            }
        }

        Instant now = Instant.now();
        TemporaryAccessGrant grant = new TemporaryAccessGrant(
                GrantId.random(),
                instanceId,
                targetRootTypeId,
                targetRootKey,
                granteeProfileId,
                grantedByProfileId,
                terminationPolicy,
                anchorPlayerUuid,
                anchorSessionEpoch,
                anchorNodeId,
                anchorProcessGenerationId,
                GrantState.ACTIVE,
                permissions,
                now,
                expiresAt,
                now);

        storagePort.save(grant);
        forgetRoot(targetRootTypeId, targetRootKey);
        return grant;
    }

    public void revokeGrant(GrantId grantId, ProfileId revokerProfileId) {
        Objects.requireNonNull(grantId, "grantId");
        Objects.requireNonNull(revokerProfileId, "revokerProfileId");

        TemporaryAccessGrant grant =
                storagePort.findById(grantId).orElseThrow(() -> new TemporaryAccessGrantNotFoundException(grantId));

        if (grant.state() != GrantState.REVOKED) {
            storagePort.updateState(grantId, GrantState.REVOKED, Instant.now());
        }
        forgetRoot(grant.targetRootTypeId(), grant.targetRootKey());
    }

    public boolean hasAccess(
            String targetRootTypeId,
            String targetRootKey,
            ProfileId granteeProfileId,
            PermissionKey permissionKey,
            Instant now,
            CurrentNodeProcessIdentity currentNodeIdentity,
            @Nullable PlayerSessionRecord sessionRecord,
            ProfileType granteeProfileType) {
        Objects.requireNonNull(targetRootTypeId, "targetRootTypeId");
        Objects.requireNonNull(targetRootKey, "targetRootKey");
        Objects.requireNonNull(granteeProfileId, "granteeProfileId");
        Objects.requireNonNull(permissionKey, "permissionKey");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(currentNodeIdentity, "currentNodeIdentity");
        Objects.requireNonNull(granteeProfileType, "granteeProfileType");

        if (granteeProfileType == ProfileType.IRONMAN && ECONOMIC_PERMISSIONS.contains(permissionKey)) {
            return false;
        }

        List<TemporaryAccessGrant> grants = activeGrantsOn(targetRootTypeId, targetRootKey, now);
        for (TemporaryAccessGrant grant : grants) {
            if (!grant.granteeProfileId().equals(granteeProfileId)) {
                continue;
            }

            if (grant.isExpired(now, currentNodeIdentity, sessionRecord)) {
                continue;
            }

            if (grant.hasPermission(permissionKey)) {
                return true;
            }
        }

        return false;
    }

    public List<TemporaryAccessGrant> getActiveGrantsForRoot(String targetRootTypeId, String targetRootKey) {
        forgetRoot(targetRootTypeId, targetRootKey);
        return activeGrantsOn(targetRootTypeId, targetRootKey, Instant.now());
    }

    public List<TemporaryAccessGrant> getActiveGrantsForGrantee(ProfileId granteeProfileId) {
        return storagePort.findActiveByGrantee(granteeProfileId);
    }

    public Optional<TemporaryAccessGrant> getGrant(GrantId grantId) {
        return storagePort.findById(grantId);
    }

    public void purgeExpired(Instant now) {
        storagePort.purgeExpired(now);
        grantsByRoot.clear();
        rootReadAt.clear();
    }
}
