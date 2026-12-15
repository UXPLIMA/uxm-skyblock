package com.uxplima.uxmskyblock.core.application.access;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.access.GrantId;
import com.uxplima.uxmskyblock.core.domain.access.GrantState;
import com.uxplima.uxmskyblock.core.domain.access.TemporaryAccessGrant;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;

public interface TemporaryAccessStoragePort {

    void save(TemporaryAccessGrant grant);

    Optional<TemporaryAccessGrant> findById(GrantId grantId);

    List<TemporaryAccessGrant> findActiveByGrantee(ProfileId granteeProfileId);

    List<TemporaryAccessGrant> findActiveByRoot(String targetRootTypeId, String targetRootKey);

    void updateState(GrantId grantId, GrantState newState, Instant updatedAt);

    void purgeExpired(Instant now);
}
