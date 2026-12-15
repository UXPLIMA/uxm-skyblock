package com.uxplima.uxmskyblock.core.application.gamemode;

import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.gamemode.AuthorityRoot;
import com.uxplima.uxmskyblock.core.domain.gamemode.RootAuthorityRecord;
import com.uxplima.uxmskyblock.core.domain.island.IslandAuthorityOutcome;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public interface RootAuthorityPort {

    IslandAuthorityOutcome acquire(AuthorityRoot root, ServerNodeId node, int leaseSeconds);

    IslandAuthorityOutcome renew(AuthorityRoot root, ServerNodeId node, long expectedEpoch, int leaseSeconds);

    IslandAuthorityOutcome takeover(AuthorityRoot root, ServerNodeId newNode, long expectedEpoch, int leaseSeconds);

    Optional<RootAuthorityRecord> find(AuthorityRoot root);
}
