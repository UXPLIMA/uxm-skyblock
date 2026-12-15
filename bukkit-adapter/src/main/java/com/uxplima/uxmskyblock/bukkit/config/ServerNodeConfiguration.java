package com.uxplima.uxmskyblock.bukkit.config;

import java.time.Duration;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.application.network.PlacementStrategies;
import com.uxplima.uxmskyblock.core.application.network.PlacementStrategy;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import org.spongepowered.configurate.ConfigurationNode;

public record ServerNodeConfiguration(
        ServerNodeId nodeId,
        String worldName,
        boolean clustered,
        String redisUri,
        Duration routeCacheTtl,
        Duration authorityLease,
        Duration authorityHeartbeatInterval,
        Placement placement) {

    public record Placement(String strategy, int capacity, double msptCeiling) {

        public static final Placement DEFAULTS =
                new Placement(PlacementStrategies.LEAST_LOADED, 1000, PlacementStrategy.DEFAULT_MSPT_CEILING);

        public Placement {
            Objects.requireNonNull(strategy, "strategy must not be null");
            if (strategy.isBlank()) {
                throw new IllegalArgumentException("placement.strategy must not be blank");
            }
            if (capacity < 1) {
                throw new IllegalArgumentException("placement.capacity must be at least 1: " + capacity);
            }
            if (!(msptCeiling > 0)) {
                throw new IllegalArgumentException("placement.mspt-ceiling must be above 0: " + msptCeiling);
            }
            strategy = strategy.trim();
        }

        static Placement load(ConfigurationNode node) {
            return new Placement(
                    node.node("strategy").getString(DEFAULTS.strategy()),
                    node.node("capacity").getInt(DEFAULTS.capacity()),
                    node.node("mspt-ceiling").getDouble(DEFAULTS.msptCeiling()));
        }
    }

    public static final Duration DEFAULT_ROUTE_CACHE_TTL = Duration.ofSeconds(15);

    public static final Duration DEFAULT_AUTHORITY_LEASE = Duration.ofMinutes(10);

    public static final Duration DEFAULT_AUTHORITY_HEARTBEAT_INTERVAL = Duration.ofMinutes(2);

    public static final String DEFAULT_WORLD_NAME = "world";
    public static final String DEFAULT_REDIS_URI = "redis://localhost:6379";

    public ServerNodeConfiguration {
        Objects.requireNonNull(nodeId, "nodeId must not be null");
        Objects.requireNonNull(worldName, "worldName must not be null");
        Objects.requireNonNull(redisUri, "redisUri must not be null");
        Objects.requireNonNull(routeCacheTtl, "routeCacheTtl must not be null");
        Objects.requireNonNull(authorityLease, "authorityLease must not be null");
        Objects.requireNonNull(authorityHeartbeatInterval, "authorityHeartbeatInterval must not be null");
        Objects.requireNonNull(placement, "placement must not be null");
        if (authorityLease.toSeconds() < 1) {
            throw new IllegalArgumentException("authority-lease must be at least a second: " + authorityLease);
        }
        if (authorityHeartbeatInterval.toSeconds() < 1) {
            throw new IllegalArgumentException(
                    "authority-heartbeat-interval must be at least a second: " + authorityHeartbeatInterval);
        }
        if (authorityHeartbeatInterval.compareTo(authorityLease) >= 0) {
            throw new IllegalArgumentException("authority-heartbeat-interval (" + authorityHeartbeatInterval
                    + ") must be shorter than authority-lease (" + authorityLease
                    + "), or the lease runs out between two beats");
        }
        if (worldName.isBlank()) {
            throw new IllegalArgumentException("world-name must not be blank");
        }
        if (clustered && redisUri.isBlank()) {
            throw new IllegalArgumentException("redis-uri must not be blank when clustered is true");
        }
    }

    public ServerNodeConfiguration(
            ServerNodeId nodeId,
            String worldName,
            boolean clustered,
            String redisUri,
            Duration routeCacheTtl,
            Duration authorityLease,
            Duration authorityHeartbeatInterval) {
        this(
                nodeId,
                worldName,
                clustered,
                redisUri,
                routeCacheTtl,
                authorityLease,
                authorityHeartbeatInterval,
                Placement.DEFAULTS);
    }

    public ServerNodeConfiguration(ServerNodeId nodeId, String worldName) {
        this(
                nodeId,
                worldName,
                false,
                "",
                DEFAULT_ROUTE_CACHE_TTL,
                DEFAULT_AUTHORITY_LEASE,
                DEFAULT_AUTHORITY_HEARTBEAT_INTERVAL);
    }

    public static ServerNodeConfiguration of(ServerNodeId nodeId, String worldName) {
        return new ServerNodeConfiguration(
                nodeId,
                worldName,
                false,
                "",
                DEFAULT_ROUTE_CACHE_TTL,
                DEFAULT_AUTHORITY_LEASE,
                DEFAULT_AUTHORITY_HEARTBEAT_INTERVAL);
    }

    public static ServerNodeConfiguration of(String nodeId, String worldName) {
        return new ServerNodeConfiguration(
                ServerNodeId.of(nodeId),
                worldName,
                false,
                "",
                DEFAULT_ROUTE_CACHE_TTL,
                DEFAULT_AUTHORITY_LEASE,
                DEFAULT_AUTHORITY_HEARTBEAT_INTERVAL);
    }

    public static ServerNodeConfiguration of(
            ServerNodeId nodeId, String worldName, boolean clustered, String redisUri) {
        return new ServerNodeConfiguration(
                nodeId,
                worldName,
                clustered,
                redisUri != null ? redisUri : "",
                DEFAULT_ROUTE_CACHE_TTL,
                DEFAULT_AUTHORITY_LEASE,
                DEFAULT_AUTHORITY_HEARTBEAT_INTERVAL);
    }

    public boolean isClustered() {
        return clustered;
    }

    public static ServerNodeConfiguration load(ConfigurationNode rootNode) {
        Objects.requireNonNull(rootNode, "rootNode must not be null");

        ConfigurationNode nodeConfig = rootNode.node("network");
        String rawNodeId = nodeConfig.node("server-name").getString();

        if (rawNodeId == null || rawNodeId.isBlank()) {
            throw new IllegalStateException(
                    "Server node identity is missing or blank! A non-empty 'network.server-name' must be set in config.conf.");
        }

        String rawWorldName = nodeConfig.node("world-name").getString();
        if (rawWorldName == null) {
            rawWorldName = rootNode.node("world-name").getString();
        }

        String worldName;
        if (rawWorldName == null) {
            worldName = DEFAULT_WORLD_NAME;
        } else if (rawWorldName.isBlank()) {
            throw new IllegalArgumentException("world-name must not be blank");
        } else {
            worldName = rawWorldName.trim();
        }

        boolean clustered = nodeConfig.node("clustered").getBoolean(false);
        String envClustered = System.getenv("SKYBLOCK_CLUSTERED");
        if (envClustered != null && !envClustered.isBlank()) {
            clustered = Boolean.parseBoolean(envClustered.trim());
        }

        String rawRedisUri = nodeConfig.node("redis-uri").getString();
        if (rawRedisUri == null || rawRedisUri.isBlank()) {
            rawRedisUri = rootNode.node("redis", "uri").getString();
        }
        String envRedisUri = System.getenv("SKYBLOCK_REDIS_URI");
        if (envRedisUri != null && !envRedisUri.isBlank()) {
            rawRedisUri = envRedisUri.trim();
        }
        String redisUri = (rawRedisUri != null && !rawRedisUri.isBlank())
                ? rawRedisUri.trim()
                : (clustered ? DEFAULT_REDIS_URI : "");

        Duration routeCacheTtl = parseSeconds(nodeConfig.node("route-cache-ttl"), DEFAULT_ROUTE_CACHE_TTL);
        Duration authorityLease = parseSeconds(nodeConfig.node("authority-lease"), DEFAULT_AUTHORITY_LEASE);
        Duration heartbeat =
                parseSeconds(nodeConfig.node("authority-heartbeat-interval"), DEFAULT_AUTHORITY_HEARTBEAT_INTERVAL);
        return new ServerNodeConfiguration(
                ServerNodeId.of(rawNodeId.trim()),
                worldName,
                clustered,
                redisUri,
                routeCacheTtl,
                authorityLease,
                heartbeat,
                Placement.load(nodeConfig.node("placement")));
    }

    private static Duration parseSeconds(ConfigurationNode node, Duration fallback) {
        String raw = node.getString();
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String trimmed = raw.strip().toLowerCase(java.util.Locale.ROOT);
        try {
            if (trimmed.endsWith("h")) {
                return Duration.ofHours(Long.parseLong(
                        trimmed.substring(0, trimmed.length() - 1).strip()));
            }
            if (trimmed.endsWith("m")) {
                return Duration.ofMinutes(Long.parseLong(
                        trimmed.substring(0, trimmed.length() - 1).strip()));
            }
            if (trimmed.endsWith("s")) {
                return Duration.ofSeconds(Long.parseLong(
                        trimmed.substring(0, trimmed.length() - 1).strip()));
            }
            return Duration.ofSeconds(Long.parseLong(trimmed));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
