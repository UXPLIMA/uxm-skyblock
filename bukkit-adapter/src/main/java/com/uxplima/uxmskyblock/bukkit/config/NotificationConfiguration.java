package com.uxplima.uxmskyblock.bukkit.config;

import java.time.Duration;
import java.util.Objects;

import com.uxplima.uxmlib.common.Durations;
import org.spongepowered.configurate.ConfigurationNode;

public record NotificationConfiguration(
        Duration readRetention, Duration sweepInterval, Duration activityRetention, Duration recoveryRetention) {

    public static final Duration DEFAULT_READ_RETENTION = Duration.ofDays(7);

    public static final Duration DEFAULT_SWEEP_INTERVAL = Duration.ofHours(6);

    public static final Duration DEFAULT_ACTIVITY_RETENTION = Duration.ofDays(30);

    public static final Duration DEFAULT_RECOVERY_RETENTION = Duration.ofDays(7);

    public NotificationConfiguration {
        Objects.requireNonNull(readRetention, "readRetention must not be null");
        Objects.requireNonNull(sweepInterval, "sweepInterval must not be null");
        if (readRetention.isNegative()) {
            throw new IllegalArgumentException("read-retention must not be negative: " + readRetention);
        }
        if (sweepInterval.isNegative() || sweepInterval.isZero()) {
            throw new IllegalArgumentException("sweep-interval must be positive: " + sweepInterval);
        }
        Objects.requireNonNull(activityRetention, "activityRetention must not be null");
        if (activityRetention.isNegative() || activityRetention.isZero()) {
            throw new IllegalArgumentException("activity-retention must be positive: " + activityRetention);
        }
        Objects.requireNonNull(recoveryRetention, "recoveryRetention must not be null");
        if (recoveryRetention.isNegative() || recoveryRetention.isZero()) {
            throw new IllegalArgumentException("recovery-retention must be positive: " + recoveryRetention);
        }
    }

    public static NotificationConfiguration defaultConfiguration() {
        return new NotificationConfiguration(
                DEFAULT_READ_RETENTION, DEFAULT_SWEEP_INTERVAL, DEFAULT_ACTIVITY_RETENTION, DEFAULT_RECOVERY_RETENTION);
    }

    public static NotificationConfiguration load(ConfigurationNode rootNode) {
        Objects.requireNonNull(rootNode, "rootNode must not be null");
        ConfigurationNode node = rootNode.node("notifications");
        if (node.virtual() || node.empty()) {
            return defaultConfiguration();
        }
        return new NotificationConfiguration(
                readDuration(node.node("read-retention"), DEFAULT_READ_RETENTION),
                readDuration(node.node("sweep-interval"), DEFAULT_SWEEP_INTERVAL),
                readDuration(node.node("activity-retention"), DEFAULT_ACTIVITY_RETENTION),
                readDuration(node.node("recovery-retention"), DEFAULT_RECOVERY_RETENTION));
    }

    private static Duration readDuration(ConfigurationNode node, Duration fallback) {
        String raw = node.getString();
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Durations.parse(raw.strip());
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
