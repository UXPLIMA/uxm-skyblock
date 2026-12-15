package com.uxplima.uxmskyblock.bukkit.config;

import java.util.Locale;
import java.util.Objects;

import com.uxplima.uxmskyblock.rest.config.RestConfiguration;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.ConfigurationNode;

public record RestApiConfiguration(
        boolean enabled,
        String host,
        int port,
        String bearerToken,
        java.time.Duration idempotencyRetention,
        int idempotencyCapacity) {

    public RestApiConfiguration(boolean enabled, String host, int port, String bearerToken) {
        this(
                enabled,
                host,
                port,
                bearerToken,
                RestConfiguration.DEFAULT_IDEMPOTENCY_RETENTION,
                RestConfiguration.DEFAULT_IDEMPOTENCY_CAPACITY);
    }

    public static final String UNSET_TOKEN = "change-me";

    public RestApiConfiguration {
        Objects.requireNonNull(host, "host must not be null");
        Objects.requireNonNull(bearerToken, "bearerToken must not be null");
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("rest.port must be between 0 and 65535: " + port);
        }
    }

    public static RestApiConfiguration defaults() {
        return new RestApiConfiguration(false, "127.0.0.1", 8080, UNSET_TOKEN);
    }

    public static RestApiConfiguration load(@Nullable ConfigurationNode rootNode) {
        if (rootNode == null) {
            return defaults();
        }
        ConfigurationNode rest = rootNode.node("rest");
        boolean enabled = rest.node("enabled").getBoolean(false);
        String host = rest.node("host").getString("127.0.0.1");
        int port = rest.node("port").getInt(8080);
        String token = rest.node("bearer-token").getString(UNSET_TOKEN);
        if (host == null || host.isBlank()) {
            host = "127.0.0.1";
        }
        if (token == null) {
            token = UNSET_TOKEN;
        }
        String retentionRaw = rest.node("idempotency-retention").getString();
        java.time.Duration retention = retentionRaw != null && !retentionRaw.isBlank()
                ? com.uxplima.uxmlib.common.Durations.parse(retentionRaw)
                : RestConfiguration.DEFAULT_IDEMPOTENCY_RETENTION;
        int capacity = rest.node("idempotency-capacity").getInt(RestConfiguration.DEFAULT_IDEMPOTENCY_CAPACITY);

        return new RestApiConfiguration(enabled, host.trim(), port, token.trim(), retention, capacity);
    }

    public boolean shouldStart() {
        return enabled && !bearerToken.isBlank() && !bearerToken.equalsIgnoreCase(UNSET_TOKEN);
    }

    public boolean refusedForDefaultToken() {
        return enabled && !shouldStart();
    }

    public RestConfiguration toRestConfiguration() {
        return new RestConfiguration(
                enabled, host.toLowerCase(Locale.ROOT), port, bearerToken, idempotencyRetention, idempotencyCapacity);
    }
}
