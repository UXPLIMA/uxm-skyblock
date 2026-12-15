package com.uxplima.uxmskyblock.core.application.oneblock;

import java.time.Instant;
import java.util.logging.Level;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import org.jspecify.annotations.Nullable;

final class OneBlockWaiting {

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(OneBlockWaiting.class.getName());

    private final OneBlockService host;

    OneBlockWaiting(OneBlockService host) {
        this.host = host;
    }

    public boolean waitBefore(IslandId islandId, String phase, @Nullable Instant until) {
        CountedIsland held = host.memory.held(islandId);
        if (held == null) {
            return false;
        }
        held.waiting.set(new OneBlockWaitPort.Waiting(islandId, phase, until));
        return true;
    }

    public boolean endWait(IslandId islandId, OneBlockWaitPort.Waiting ended) {
        CountedIsland held = host.memory.held(islandId);
        return held != null && held.waiting.compareAndSet(ended, null);
    }

    public boolean storeWait(IslandId islandId) {
        CountedIsland held = host.memory.held(islandId);
        if (held == null) {
            return false;
        }
        OneBlockWaitPort.Waiting now = held.waiting.get();
        try {
            if (now == null) {
                host.waits.clear(islandId);
            } else {
                host.waits.set(now);
            }
            return true;
        } catch (RuntimeException failed) {
            LOGGER.log(
                    Level.WARNING,
                    failed,
                    () -> "Writing the OneBlock wait of island " + islandId + " failed; it is kept in memory.");
            return false;
        }
    }

    public java.util.List<OneBlockWaitPort.Waiting> timedWaits() {
        java.util.List<OneBlockWaitPort.Waiting> timed = new java.util.ArrayList<>();
        for (CountedIsland held : host.counted.values()) {
            OneBlockWaitPort.Waiting now = held.waiting.get();
            if (now != null && now.timed()) {
                timed.add(now);
            }
        }
        return timed;
    }
}
