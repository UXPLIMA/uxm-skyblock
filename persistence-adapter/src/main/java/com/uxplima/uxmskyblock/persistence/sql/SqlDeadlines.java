package com.uxplima.uxmskyblock.persistence.sql;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

public final class SqlDeadlines {

    public static final Duration DEFAULT_LOCK_TIMEOUT = Duration.ofSeconds(1);

    public static final Duration DEFAULT_IDLE_IN_TRANSACTION = Duration.ofSeconds(5);

    private SqlDeadlines() {}

    public static String apply(String jdbcUrl, Duration lockTimeout, Duration idleInTransaction) {
        Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        requirePositive(lockTimeout, "lockTimeout");
        requirePositive(idleInTransaction, "idleInTransaction");
        String lower = jdbcUrl.toLowerCase(Locale.ROOT);
        if (lower.startsWith("jdbc:mariadb:") || lower.startsWith("jdbc:mysql:")) {
            if (lower.contains("innodb_lock_wait_timeout")) {
                return jdbcUrl;
            }
            long seconds = Math.max(1, (lockTimeout.toMillis() + 999) / 1000);
            if (lower.contains("sessionvariables=")) {
                int at = lower.indexOf("sessionvariables=") + "sessionvariables=".length();
                return jdbcUrl.substring(0, at) + "innodb_lock_wait_timeout=" + seconds + "," + jdbcUrl.substring(at);
            }
            return withParameter(jdbcUrl, "sessionVariables=innodb_lock_wait_timeout=" + seconds);
        }
        if (lower.startsWith("jdbc:postgresql:")) {
            if (lower.contains("options=")) {
                return jdbcUrl;
            }
            String options = "-c lock_timeout=" + lockTimeout.toMillis() + " -c idle_in_transaction_session_timeout="
                    + idleInTransaction.toMillis();
            return withParameter(
                    jdbcUrl,
                    "options="
                            + URLEncoder.encode(options, StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return jdbcUrl;
    }

    private static String withParameter(String jdbcUrl, String parameter) {
        return jdbcUrl + (jdbcUrl.indexOf('?') >= 0 ? "&" : "?") + parameter;
    }

    private static void requirePositive(Duration duration, String name) {
        Objects.requireNonNull(duration, name);
        if (duration.isNegative() || duration.isZero()) {
            throw new IllegalArgumentException(name + " must be positive: " + duration);
        }
    }
}
