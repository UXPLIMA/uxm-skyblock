package com.uxplima.uxmskyblock.core.application.scheduler;

import java.time.Duration;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public interface SchedulerPort {

    void onGlobal(Runnable task);

    void onRegion(String worldName, int chunkX, int chunkZ, Runnable task);

    void onEntity(PlayerUuid playerUuid, Runnable task);

    default void onEntity(UUID playerUuid, Runnable task) {
        onEntity(PlayerUuid.of(playerUuid), task);
    }

    default void onEntity(PlayerUuid playerUuid, Runnable task, Runnable retired) {
        onEntity(playerUuid, task);
    }

    default void onEntity(UUID playerUuid, Runnable task, Runnable retired) {
        onEntity(PlayerUuid.of(playerUuid), task, retired);
    }

    default boolean onGlobalThread() {
        return false;
    }

    default boolean ownsEntity(PlayerUuid playerUuid) {
        return false;
    }

    default boolean ownsEntity(UUID playerUuid) {
        return ownsEntity(PlayerUuid.of(playerUuid));
    }

    void async(Runnable task);

    void asyncAfter(Duration delay, Runnable task);

    void laterGlobal(Duration delay, Runnable task);

    AutoCloseable repeatGlobal(Runnable task, Duration initialDelay, Duration period);

    AutoCloseable repeatAsync(Runnable task, Duration initialDelay, Duration period);
}
