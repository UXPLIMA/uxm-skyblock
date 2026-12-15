package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.util.Objects;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.bukkit.config.NotificationConfiguration;
import com.uxplima.uxmskyblock.core.application.notification.NotificationService;
import com.uxplima.uxmskyblock.core.application.recycle.IslandRecycleService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.persistence.bootstrap.PersistenceBootstrap;
import org.jspecify.annotations.Nullable;

final class Housekeeping implements AutoCloseable {

    private static final Logger LOGGER = Logger.getLogger(Housekeeping.class.getName());

    private final SchedulerPort scheduler;
    private final NotificationConfiguration notificationConfig;
    private final @Nullable IslandRecycleService recycleService;
    private final com.uxplima.uxmskyblock.core.application.snapshot.IslandRestoreService restoreService;
    private final com.uxplima.uxmskyblock.core.application.backup.BackupService backupService;
    private final com.uxplima.uxmskyblock.core.domain.storage.StorageBucket backupBucket;
    private final NotificationService notificationService;
    private final com.uxplima.uxmskyblock.core.application.activity.ActivityFeedService activityFeedService;
    private final com.uxplima.uxmskyblock.core.application.economy.EconomySagaPort economySagaPort;
    private final com.uxplima.uxmskyblock.core.application.inventory.InventoryMutationJournalPort journalPort;
    private @Nullable AutoCloseable sweep;

    Housekeeping(
            GameplayWiring gameplay, PersistenceBootstrap persistence, NotificationConfiguration notificationConfig) {
        this.scheduler = gameplay.scheduler();
        this.notificationConfig = Objects.requireNonNull(notificationConfig, "notificationConfig must not be null");
        this.recycleService = gameplay.recycleService();
        this.restoreService = gameplay.islandRestoreService();
        this.backupService = gameplay.backupService();
        this.backupBucket = gameplay.backupBucket();
        this.notificationService = gameplay.notificationService();
        this.activityFeedService = gameplay.activityFeedService();
        this.economySagaPort = persistence.economySagaPort();
        this.journalPort = persistence.mutationJournalPort();
    }

    void start() {
        this.sweep = scheduler.repeatAsync(
                () -> {
                    sweepReadNotifications();
                    sweepOldActivity();
                    sweepSettledRecoveryRecords();
                },
                notificationConfig.sweepInterval(),
                notificationConfig.sweepInterval());
    }

    void recoverAfterStart() {
        recoverIncompleteRecycles();
        resumeInterruptedRestores();
    }

    private void sweepOldActivity() {
        try {
            int swept = activityFeedService.purgeOlderThan(
                    java.time.Instant.now().minus(notificationConfig.activityRetention()));
            if (swept > 0) {
                LOGGER.fine(() -> "Swept " + swept + " activity events an island's feed had outgrown.");
            }
        } catch (RuntimeException e) {
            LOGGER.log(
                    java.util.logging.Level.WARNING, "Sweeping the activity feed failed. The next sweep retries.", e);
        }
    }

    private void sweepSettledRecoveryRecords() {
        java.time.Instant before = java.time.Instant.now().minus(notificationConfig.recoveryRetention());
        try {
            int journals = journalPort.purgeSettledBefore(before);
            int sagas = economySagaPort.purgeSettledBefore(before);
            if (journals + sagas > 0) {
                LOGGER.fine(() ->
                        "Swept " + journals + " settled inventory journals and " + sagas + " settled economy sagas.");
            }
        } catch (RuntimeException e) {
            LOGGER.log(
                    java.util.logging.Level.WARNING,
                    "Sweeping the settled recovery records failed. The next sweep retries.",
                    e);
        }
    }

    private void sweepReadNotifications() {
        try {
            int swept =
                    notificationService.purgeRead(java.time.Instant.now().minus(notificationConfig.readRetention()));
            if (swept > 0) {
                LOGGER.fine(() -> "Swept " + swept + " notifications that had been read.");
            }
        } catch (RuntimeException e) {
            LOGGER.log(
                    java.util.logging.Level.WARNING,
                    "Sweeping the notifications already read failed. The next sweep retries.",
                    e);
        }
    }

    void tellTheFeedWhenAMissionFinishes(GameplayWiring gameplay) {
        com.uxplima.uxmskyblock.core.application.mission.IslandMissionService missions = gameplay.missionService();
        if (missions == null) {
            return;
        }
        missions.setFinishedListener(finished -> scheduler.async(() -> {
            try {
                activityFeedService.record(
                        finished.islandId().value().toString(),
                        finished.profileId(),
                        com.uxplima.uxmskyblock.core.domain.activity.ActivityEventType.MISSION_COMPLETED,
                        com.uxplima.uxmskyblock.core.domain.activity.ActivityVisibility.MEMBERS_ONLY,
                        "activity.mission_completed",
                        java.util.Map.of("mission", finished.definition().displayName()));
            } catch (RuntimeException e) {
                LOGGER.log(java.util.logging.Level.WARNING, "Writing a finished mission into the feed failed.", e);
            }
        }));
    }

    private void resumeInterruptedRestores() {
        scheduler.async(() -> {
            try {
                restoreService.resumeUnfinished(backupBucket, backupService::loadManifest);
            } catch (RuntimeException e) {
                LOGGER.log(
                        java.util.logging.Level.WARNING,
                        "Finishing the restores a stop left half done failed. The islands stay frozen.",
                        e);
            }
        });
    }

    private void recoverIncompleteRecycles() {
        IslandRecycleService recycleService = this.recycleService;
        if (recycleService == null) {
            return;
        }
        scheduler.async(() -> {
            try {
                recycleService.recoverIncompleteOperations();
            } catch (RuntimeException e) {
                LOGGER.log(
                        java.util.logging.Level.WARNING,
                        "Finishing the island resets a crash left half done failed.",
                        e);
            }
        });
    }

    @Override
    public void close() {
        AutoCloseable running = this.sweep;
        this.sweep = null;
        if (running == null) {
            return;
        }
        try {
            running.close();
        } catch (Exception e) {
            LOGGER.log(java.util.logging.Level.WARNING, "Stopping the notification sweep failed.", e);
        }
    }
}
