package com.uxplima.uxmskyblock.bukkit.session;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.session.SessionState;
import org.jspecify.annotations.Nullable;

public final class ActiveSession {
    private final PlayerUuid playerUuid;
    private volatile ProfileId activeProfileId;
    private final AtomicLong sessionEpoch;
    private final AtomicLong lastDurableVersion;
    private final java.util.concurrent.locks.ReentrantLock writes = new java.util.concurrent.locks.ReentrantLock();
    private final AtomicReference<SessionState> state = new AtomicReference<>(SessionState.ACTIVE);
    private final AtomicReference<@Nullable AutoCloseable> heartbeatTask = new AtomicReference<>(null);
    private final AtomicReference<@Nullable AutoCloseable> checkpointTask = new AtomicReference<>(null);
    private volatile boolean inPlay;
    private final java.util.concurrent.atomic.AtomicInteger selfWrites =
            new java.util.concurrent.atomic.AtomicInteger();
    private static final long NEVER_HELD = Long.MIN_VALUE;

    private final AtomicLong heldUntilNanos = new AtomicLong(NEVER_HELD);

    public ActiveSession(PlayerUuid playerUuid, ProfileId activeProfileId, long sessionEpoch, long lastDurableVersion) {
        this(playerUuid, activeProfileId, sessionEpoch, lastDurableVersion, SessionState.ACTIVE);
    }

    public ActiveSession(
            PlayerUuid playerUuid,
            ProfileId activeProfileId,
            long sessionEpoch,
            long lastDurableVersion,
            SessionState initialState) {
        this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
        this.activeProfileId = Objects.requireNonNull(activeProfileId, "activeProfileId");
        this.sessionEpoch = new AtomicLong(sessionEpoch);
        this.lastDurableVersion = new AtomicLong(lastDurableVersion);
        this.state.set(Objects.requireNonNull(initialState, "initialState"));
    }

    public PlayerUuid playerUuid() {
        return playerUuid;
    }

    public ProfileId activeProfileId() {
        return activeProfileId;
    }

    public void setActiveProfileId(ProfileId activeProfileId) {
        this.activeProfileId = Objects.requireNonNull(activeProfileId, "activeProfileId");
    }

    public long sessionEpoch() {
        return sessionEpoch.get();
    }

    public long lastDurableVersion() {
        return lastDurableVersion.get();
    }

    public void setLastDurableVersion(long version) {
        this.lastDurableVersion.set(version);
    }

    public java.util.concurrent.locks.ReentrantLock writes() {
        return writes;
    }

    public boolean inPlay(long nowNanos) {
        long heldUntil = heldUntilNanos.get();
        return inPlay && !isFenced() && heldUntil != NEVER_HELD && nowNanos - heldUntil < 0;
    }

    public void holdUntil(long untilNanos) {
        heldUntilNanos.accumulateAndGet(
                untilNanos, (held, offered) -> held == NEVER_HELD || offered - held > 0 ? offered : held);
    }

    public long heldUntilNanos() {
        return heldUntilNanos.get();
    }

    public void enterPlay() {
        inPlay = true;
    }

    public void leavePlay() {
        inPlay = false;
    }

    public void selfWriteBegun() {
        selfWrites.incrementAndGet();
    }

    public void selfWriteLanded() {
        selfWrites.decrementAndGet();
    }

    public boolean selfWriteOutstanding() {
        return selfWrites.get() > 0;
    }

    public boolean isFenced() {
        return state.get() == SessionState.LOCAL_FENCED;
    }

    public SessionState state() {
        SessionState s = state.get();
        return s != null ? s : SessionState.ACTIVE;
    }

    public void attachTasks(AutoCloseable heartbeat, AutoCloseable checkpoint) {
        Objects.requireNonNull(heartbeat, "heartbeat");
        Objects.requireNonNull(checkpoint, "checkpoint");
        heartbeatTask.set(heartbeat);
        checkpointTask.set(checkpoint);
        if (isFenced()) {
            closeTasks();
        }
    }

    public void fence() {
        state.set(SessionState.LOCAL_FENCED);
        closeTasks();
    }

    @SuppressWarnings("EmptyCatch")
    public void closeTasks() {
        AutoCloseable hb = heartbeatTask.getAndSet(null);
        if (hb != null) {
            try {
                hb.close();
            } catch (Exception ignored) {
                // ignored
            }
        }
        AutoCloseable cp = checkpointTask.getAndSet(null);
        if (cp != null) {
            try {
                cp.close();
            } catch (Exception ignored) {
                // ignored
            }
        }
    }
}
