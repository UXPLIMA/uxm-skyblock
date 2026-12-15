package com.uxplima.uxmskyblock.bukkit.session;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.bukkit.inventory.BukkitInventorySerializer;
import com.uxplima.uxmskyblock.core.application.inventory.ProfileHandoffFinalizationPort;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.application.session.PlayerSessionAuthorityPort;
import com.uxplima.uxmskyblock.core.domain.inventory.ProfileInventoryMutationOutcome;
import com.uxplima.uxmskyblock.core.domain.inventory.ProfileInventoryRecord;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import com.uxplima.uxmskyblock.core.domain.session.SessionAuthorityOutcome;

final class SessionShutdown {

    private static final Logger LOGGER = Logger.getLogger(SessionShutdown.class.getName());

    private final ServerNodeId nodeId;
    private final PlayerSessionAuthorityPort sessionAuthorityPort;
    private final ProfileHandoffFinalizationPort handoffFinalizationPort;
    private final SchedulerPort schedulerPort;
    private final SessionHooks hooks;

    SessionShutdown(
            ServerNodeId nodeId,
            PlayerSessionAuthorityPort sessionAuthorityPort,
            ProfileHandoffFinalizationPort handoffFinalizationPort,
            SchedulerPort schedulerPort,
            SessionHooks hooks) {
        this.nodeId = Objects.requireNonNull(nodeId, "nodeId");
        this.sessionAuthorityPort = Objects.requireNonNull(sessionAuthorityPort, "sessionAuthorityPort");
        this.handoffFinalizationPort = Objects.requireNonNull(handoffFinalizationPort, "handoffFinalizationPort");
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort");
        this.hooks = Objects.requireNonNull(hooks, "hooks");
    }

    private Optional<ProfileInventoryRecord> heldState(ActiveSession session) {
        Player player = Bukkit.getPlayer(session.playerUuid().value());
        if (player == null || !player.isOnline() || !schedulerPort.ownsEntity(session.playerUuid())) {
            return Optional.empty();
        }
        return Optional.of(BukkitInventorySerializer.snapshotPlayer(
                player, session.activeProfileId(), session.lastDurableVersion()));
    }

    void drain(Collection<ActiveSession> sessions) {
        for (ActiveSession session : sessions) {
            if (session.isFenced()) {
                continue;
            }
            session.closeTasks();
            try {
                Player online = Bukkit.getPlayer(session.playerUuid().value());
                if (online != null && online.isOnline() && schedulerPort.ownsEntity(session.playerUuid())) {
                    hooks.runStopping(online);
                }
                Optional<ProfileInventoryRecord> held = heldState(session);

                SessionAuthorityOutcome drainOutcome =
                        sessionAuthorityPort.drain(session.playerUuid(), nodeId, session.sessionEpoch());
                if (!drainOutcome.isSuccess()) {
                    LOGGER.log(Level.SEVERE, "Failed to drain session during shutdown for {0}: {1}", new Object[] {
                        session.playerUuid(), drainOutcome
                    });
                    continue;
                }

                if (held.isEmpty()) {
                    LOGGER.log(
                            Level.WARNING,
                            "The inventory of {0} could not be read at shutdown; the last checkpoint stands.",
                            session.playerUuid());
                    sessionAuthorityPort.releaseToOffline(session.playerUuid(), nodeId, session.sessionEpoch());
                    continue;
                }

                ProfileInventoryMutationOutcome outcome = handoffFinalizationPort.finalizeHandoffFlush(
                        session.playerUuid(),
                        session.activeProfileId(),
                        nodeId,
                        session.sessionEpoch(),
                        session.lastDurableVersion(),
                        held.get());

                if (outcome instanceof ProfileInventoryMutationOutcome.Success succ) {
                    session.setLastDurableVersion(succ.newVersion());
                    sessionAuthorityPort.releaseToOffline(session.playerUuid(), nodeId, session.sessionEpoch());
                } else {
                    LOGGER.log(
                            Level.SEVERE,
                            "Handoff finalization flush failed during shutdown for {0}: {1}",
                            new Object[] {session.playerUuid(), outcome});
                }
            } catch (Exception e) {
                LOGGER.log(Level.SEVERE, "Error draining session during shutdown for " + session.playerUuid(), e);
            }
        }
    }
}
