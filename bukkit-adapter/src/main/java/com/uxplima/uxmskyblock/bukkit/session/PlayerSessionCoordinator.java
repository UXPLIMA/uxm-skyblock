package com.uxplima.uxmskyblock.bukkit.session;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.inventory.BukkitInventorySerializer;
import com.uxplima.uxmskyblock.bukkit.listener.IslandProtectionListener;
import com.uxplima.uxmskyblock.core.application.inventory.ProfileHandoffFinalizationPort;
import com.uxplima.uxmskyblock.core.application.inventory.ProfileInventoryCheckpointPort;
import com.uxplima.uxmskyblock.core.application.profile.SwitchProfileUseCase;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.application.session.PlayerSessionAuthorityPort;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.inventory.ProfileInventoryMutationOutcome;
import com.uxplima.uxmskyblock.core.domain.inventory.ProfileInventoryRecord;
import com.uxplima.uxmskyblock.core.domain.session.PlayerSessionRecord;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import com.uxplima.uxmskyblock.core.domain.session.SessionAuthorityOutcome;
import org.jspecify.annotations.Nullable;

public final class PlayerSessionCoordinator {

    private final SessionJoins joins = new SessionJoins(this);

    private static final Logger LOGGER = Logger.getLogger(PlayerSessionCoordinator.class.getName());

    final ServerNodeId nodeId;
    final PlayerSessionAuthorityPort sessionAuthorityPort;
    final ProfileInventoryCheckpointPort inventoryCheckpointPort;
    private final ProfileHandoffFinalizationPort handoffFinalizationPort;
    final SwitchProfileUseCase switchProfileUseCase;
    final CutShortOperations cutShort;
    final SchedulerPort schedulerPort;
    final IslandProtectionListener protectionListener;
    final Duration heartbeatInterval;
    final Duration checkpointInterval;

    final ConcurrentMap<UUID, ActiveSession> activeSessions = new ConcurrentHashMap<>();
    final Messages messages;
    final java.util.function.LongSupplier nanoClock;
    private final ProfileSwitchFlow switchFlow;
    private final SessionShutdown shutdownFlow;
    private final ServerHandoff serverHandoff;
    private final SessionHooks hooks = new SessionHooks();
    final LoginQueue loginQueue;

    public PlayerSessionCoordinator(
            ServerNodeId nodeId,
            PlayerSessionAuthorityPort sessionAuthorityPort,
            ProfileInventoryCheckpointPort inventoryCheckpointPort,
            ProfileHandoffFinalizationPort handoffFinalizationPort,
            SwitchProfileUseCase switchProfileUseCase,
            com.uxplima.uxmskyblock.core.application.inventory.InventoryJournalRecovery journalRecovery,
            SchedulerPort schedulerPort,
            IslandProtectionListener protectionListener,
            Duration heartbeatInterval,
            Duration checkpointInterval,
            Messages messages) {
        this(
                nodeId,
                sessionAuthorityPort,
                inventoryCheckpointPort,
                handoffFinalizationPort,
                switchProfileUseCase,
                journalRecovery,
                schedulerPort,
                protectionListener,
                heartbeatInterval,
                checkpointInterval,
                messages,
                System::nanoTime);
    }

    public PlayerSessionCoordinator(
            ServerNodeId nodeId,
            PlayerSessionAuthorityPort sessionAuthorityPort,
            ProfileInventoryCheckpointPort inventoryCheckpointPort,
            ProfileHandoffFinalizationPort handoffFinalizationPort,
            SwitchProfileUseCase switchProfileUseCase,
            com.uxplima.uxmskyblock.core.application.inventory.InventoryJournalRecovery journalRecovery,
            SchedulerPort schedulerPort,
            IslandProtectionListener protectionListener,
            Duration heartbeatInterval,
            Duration checkpointInterval,
            Messages messages,
            java.util.function.LongSupplier nanoClock) {
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock");
        this.nodeId = Objects.requireNonNull(nodeId, "nodeId");
        this.sessionAuthorityPort = Objects.requireNonNull(sessionAuthorityPort, "sessionAuthorityPort");
        this.inventoryCheckpointPort = Objects.requireNonNull(inventoryCheckpointPort, "inventoryCheckpointPort");
        this.handoffFinalizationPort = Objects.requireNonNull(handoffFinalizationPort, "handoffFinalizationPort");
        this.switchProfileUseCase = Objects.requireNonNull(switchProfileUseCase, "switchProfileUseCase");
        this.cutShort = new CutShortOperations(journalRecovery, nodeId);
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort");
        this.protectionListener = Objects.requireNonNull(protectionListener, "protectionListener");
        this.heartbeatInterval = Objects.requireNonNull(heartbeatInterval, "heartbeatInterval");
        this.checkpointInterval = Objects.requireNonNull(checkpointInterval, "checkpointInterval");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.switchFlow = new ProfileSwitchFlow(
                this.nodeId,
                this.switchProfileUseCase,
                this.cutShort,
                this.schedulerPort,
                this.protectionListener,
                this.messages,
                activeSessions::get,
                this::runLeftHooks,
                this::runActiveHooks,
                this.nanoClock);
        this.shutdownFlow = new SessionShutdown(
                this.nodeId, this.sessionAuthorityPort, this.handoffFinalizationPort, this.schedulerPort, hooks);
        this.loginQueue = new LoginQueue(this.schedulerPort, this.messages, this.nanoClock, joins::attemptJoin);
        this.serverHandoff = new ServerHandoff(
                this.nodeId,
                this.sessionAuthorityPort,
                this.handoffFinalizationPort,
                this.schedulerPort,
                this.protectionListener,
                this.nanoClock,
                activeSessions,
                this::selfFencePlayer,
                player -> joins.attemptJoin(player, this.nanoClock.getAsLong(), true));
    }

    public ServerNodeId nodeId() {
        return nodeId;
    }

    public @Nullable ActiveSession getActiveSession(UUID playerUuid) {
        return activeSessions.get(playerUuid);
    }

    public boolean inPlay(UUID playerUuid) {
        ActiveSession session = activeSessions.get(playerUuid);
        return session != null && session.inPlay(nanoClock.getAsLong());
    }

    public Optional<ProfileId> activeProfile(PlayerUuid playerUuid) {
        ActiveSession session = activeSessions.get(playerUuid.value());
        if (session != null && !session.isFenced()) {
            return Optional.of(session.activeProfileId());
        }
        return Optional.empty();
    }

    public Optional<ProfileId> activeProfile(UUID rawUuid) {
        return activeProfile(new PlayerUuid(rawUuid));
    }

    public Optional<ProfileId> findDurableActiveProfile(UUID playerUuid) {
        ActiveSession session = activeSessions.get(playerUuid);
        if (session != null && !session.isFenced()) {
            return Optional.of(session.activeProfileId());
        }
        return sessionAuthorityPort.findSession(new PlayerUuid(playerUuid)).map(PlayerSessionRecord::activeProfileId);
    }

    public void settleCargoWith(com.uxplima.uxmskyblock.core.application.inventory.CargoJournalRecovery recovery) {
        cutShort.settleCargoWith(recovery);
    }

    public void settleTradesWith(com.uxplima.uxmskyblock.core.application.inventory.TradeJournalRecovery recovery) {
        cutShort.settleTradesWith(recovery);
    }

    public void selfFencePlayer(PlayerUuid playerUuid, String reason) {
        ActiveSession session = activeSessions.remove(playerUuid.value());
        if (session != null) {
            session.fence();
            protectionListener.removeActiveProfile(playerUuid);
        }
        LOGGER.log(Level.SEVERE, "Runtime self-fencing player {0}: {1}", new Object[] {playerUuid, reason});
        schedulerPort.onEntity(playerUuid, () -> {
            Player player = Bukkit.getPlayer(playerUuid.value());
            if (player != null && player.isOnline()) {
                player.kick(messages.render(player, "session.lease_lost"));
            }
        });
    }

    public void whenSessionActive(java.util.function.Consumer<Player> hook) {
        hooks.whenActive(hook);
    }

    public void whenProfileLeft(java.util.function.BiConsumer<Player, ProfileId> hook) {
        hooks.whenLeft(hook);
    }

    public void whenStopping(java.util.function.Consumer<Player> hook) {
        hooks.whenStopping(hook);
    }

    void runActiveHooks(Player player) {
        hooks.runActive(player);
    }

    private void runLeftHooks(Player player, ProfileId left) {
        hooks.runLeft(player, left);
    }

    public void handlePlayerJoin(Player player) {
        Objects.requireNonNull(player, "player");
        joins.attemptJoin(player, nanoClock.getAsLong(), false);
    }

    static final Duration LOGIN_WAIT = LoginQueue.LOGIN_WAIT;

    public void checkpointPlayer(PlayerUuid playerUuid) {
        ActiveSession session = activeSessions.get(playerUuid.value());
        if (session == null || session.isFenced()) {
            return;
        }

        schedulerPort.onEntity(playerUuid, () -> {
            Player player = Bukkit.getPlayer(playerUuid.value());
            if (player == null || !player.isOnline() || session.isFenced()) {
                return;
            }
            ProfileInventoryRecord taken = BukkitInventorySerializer.snapshotPlayer(
                    player, session.activeProfileId(), session.lastDurableVersion());
            org.bukkit.inventory.Inventory top = player.getOpenInventory().getTopInventory();
            WritesPlayerStateItself selfWriting =
                    WritesPlayerStateItself.of(top).orElse(null);
            if (top != null && selfWriting != null) {
                org.bukkit.inventory.ItemStack[] asStored = selfWriting.inventoryAsStored(player, top);
                if (asStored == null) {
                    return;
                }
                taken = taken.withInventoryNbt(
                        taken.version(), BukkitInventorySerializer.serializeItemStacks(asStored));
            }
            ProfileInventoryRecord snapshot = taken;

            schedulerPort.async(() -> {
                if (session.isFenced()) {
                    return;
                }
                if (!session.writes().tryLock()) {
                    return;
                }
                try {
                    checkpointNow(playerUuid, session, snapshot);
                } finally {
                    session.writes().unlock();
                }
            });
        });
    }

    private void checkpointNow(PlayerUuid playerUuid, ActiveSession session, ProfileInventoryRecord snapshot) {
        ProfileInventoryMutationOutcome outcome;
        try {
            outcome = inventoryCheckpointPort.checkpointInventory(
                    playerUuid,
                    session.activeProfileId(),
                    nodeId,
                    session.sessionEpoch(),
                    snapshot.version(),
                    snapshot);
        } catch (RuntimeException e) {
            LOGGER.log(
                    Level.WARNING,
                    "Ambient checkpoint failed for " + playerUuid.value() + "; the next one writes the same state",
                    e);
            return;
        }

        if (outcome instanceof ProfileInventoryMutationOutcome.Success succ) {
            session.setLastDurableVersion(succ.newVersion());
        } else {
            LOGGER.log(Level.WARNING, "Ambient checkpoint rejected for {0}: {1}", new Object[] {playerUuid, outcome});
        }
    }

    public void handlePlayerQuit(Player player) {
        Objects.requireNonNull(player, "player");
        UUID rawUuid = player.getUniqueId();
        ActiveSession session = activeSessions.remove(rawUuid);
        if (session == null || session.isFenced()) {
            return;
        }

        session.closeTasks();
        protectionListener.removeActiveProfile(session.playerUuid());

        ProfileInventoryRecord snapshot = BukkitInventorySerializer.snapshotPlayer(
                player, session.activeProfileId(), session.lastDurableVersion());

        schedulerPort.async(() -> {
            try {
                SessionAuthorityOutcome drainOutcome =
                        sessionAuthorityPort.drain(session.playerUuid(), nodeId, session.sessionEpoch());
                if (!(drainOutcome instanceof SessionAuthorityOutcome.Success)) {
                    LOGGER.log(Level.SEVERE, "Failed to drain session on quit for {0}: {1}", new Object[] {
                        session.playerUuid(), drainOutcome
                    });
                    return;
                }

                ProfileInventoryMutationOutcome outcome = handoffFinalizationPort.finalizeHandoffFlush(
                        session.playerUuid(),
                        session.activeProfileId(),
                        nodeId,
                        session.sessionEpoch(),
                        session.lastDurableVersion(),
                        snapshot);

                if (outcome instanceof ProfileInventoryMutationOutcome.Success succ) {
                    session.setLastDurableVersion(succ.newVersion());
                    sessionAuthorityPort.releaseToOffline(session.playerUuid(), nodeId, session.sessionEpoch());
                } else {
                    LOGGER.log(Level.SEVERE, "Handoff finalization flush failed on quit for {0}: {1}", new Object[] {
                        session.playerUuid(), outcome
                    });
                }
            } catch (Exception e) {
                LOGGER.log(Level.SEVERE, "Error finalizing handoff flush on quit for " + session.playerUuid(), e);
            }
        });
    }

    public java.util.concurrent.CompletableFuture<Boolean> handOff(Player player, ServerNodeId target) {
        return serverHandoff.handOff(player, target);
    }

    void reclaimIfStillHere(Player player) {
        serverHandoff.reclaimIfStillHere(player);
    }

    public void switchProfile(Player player, ProfileId targetProfileId) {
        switchFlow.switchProfile(player, targetProfileId);
    }

    public void shutdown() {
        shutdownFlow.drain(activeSessions.values());
        activeSessions.clear();
    }
}
