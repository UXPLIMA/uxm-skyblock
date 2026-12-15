package com.uxplima.uxmskyblock.core.application.island;

import java.time.Duration;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.domain.island.IslandAuthoritySweep;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;

public final class IslandAuthorityService {

    private static final Logger LOGGER = Logger.getLogger(IslandAuthorityService.class.getName());

    public static final Duration DEFAULT_LEASE = Duration.ofMinutes(10);

    public static final Duration DEFAULT_HEARTBEAT_INTERVAL = Duration.ofMinutes(2);

    private final IslandAuthorityPort authorityPort;
    private final ServerNodeId nodeId;
    private final java.util.List<String> worlds;
    private final Duration lease;

    public IslandAuthorityService(
            IslandAuthorityPort authorityPort, ServerNodeId nodeId, String worldName, Duration lease) {
        this(authorityPort, nodeId, java.util.List.of(Objects.requireNonNull(worldName, "worldName")), lease);
    }

    public IslandAuthorityService(
            IslandAuthorityPort authorityPort, ServerNodeId nodeId, java.util.List<String> worlds, Duration lease) {
        this.authorityPort = Objects.requireNonNull(authorityPort, "authorityPort must not be null");
        this.nodeId = Objects.requireNonNull(nodeId, "nodeId must not be null");
        this.worlds = java.util.List.copyOf(worlds);
        if (this.worlds.isEmpty()) {
            throw new IllegalArgumentException("islands are made in at least one world");
        }
        Objects.requireNonNull(lease, "lease must not be null");
        if (lease.toSeconds() < 1) {
            throw new IllegalArgumentException("the lease must be at least a second: " + lease);
        }
        this.lease = lease;
    }

    public Duration lease() {
        return lease;
    }

    public int leaseSeconds() {
        long seconds = lease.toSeconds();
        return seconds > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) seconds;
    }

    public IslandAuthoritySweep heartbeat() {
        int renewed = 0;
        int takenOver = 0;
        int acquired = 0;
        for (String worldName : worlds) {
            IslandAuthoritySweep swept = sweep(worldName);
            renewed += swept.renewed();
            takenOver += swept.takenOver();
            acquired += swept.acquired();
        }
        return new IslandAuthoritySweep(renewed, takenOver, acquired);
    }

    private IslandAuthoritySweep sweep(String worldName) {
        try {
            IslandAuthoritySweep swept = authorityPort.sweepAuthority(nodeId, worldName, leaseSeconds());
            if (swept.takenOver() > 0 || swept.acquired() > 0) {
                LOGGER.info(() -> "Island authority: renewed " + swept.renewed() + ", took over " + swept.takenOver()
                        + ", claimed " + swept.acquired() + " in world " + worldName + ".");
            } else if (swept.renewed() > 0) {
                LOGGER.fine(
                        () -> "Island authority: renewed " + swept.renewed() + " leases in world " + worldName + ".");
            }
            return swept;
        } catch (RuntimeException e) {
            LOGGER.log(
                    Level.WARNING,
                    e,
                    () -> "The island authority heartbeat failed in world " + worldName
                            + ". The next one tries again.");
            return IslandAuthoritySweep.NOTHING;
        }
    }
}
