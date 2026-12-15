package com.uxplima.uxmskyblock.persistence.sql;

import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public final class JdbcDrivers {

    private JdbcDrivers() {}

    public static Optional<String> driverClassFor(String jdbcUrl) {
        Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        String lower = jdbcUrl.toLowerCase(Locale.ROOT);
        if (lower.startsWith("jdbc:postgresql:")) {
            return Optional.of("org.postgresql.Driver");
        }
        if (lower.startsWith("jdbc:mariadb:") || lower.startsWith("jdbc:mysql:")) {
            return Optional.of("org.mariadb.jdbc.Driver");
        }
        return Optional.empty();
    }

    public static Driver register(String jdbcUrl) {
        Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        Optional<String> shipped = driverClassFor(jdbcUrl);
        if (shipped.isPresent()) {
            try {
                Class.forName(shipped.get(), true, JdbcDrivers.class.getClassLoader());
            } catch (ClassNotFoundException missing) {
                // ignored
            }
        }
        try {
            return DriverManager.getDriver(jdbcUrl);
        } catch (SQLException none) {
            throw new IllegalStateException(
                    "No JDBC driver on this server accepts the database URL. The plugin fetches drivers for "
                            + "MariaDB and PostgreSQL, and the server carries MySQL's.",
                    none);
        }
    }
}
