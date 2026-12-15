package com.uxplima.uxmskyblock.persistence.sql;

import java.util.Objects;

import com.uxplima.uxmlib.storage.sql.Dialect;

public final class SupportedDialects {

    private SupportedDialects() {
        throw new UnsupportedOperationException("SupportedDialects is a check, not a thing to hold.");
    }

    public static void require(Dialect dialect, String subsystem) {
        Objects.requireNonNull(dialect, "dialect must not be null");
        Objects.requireNonNull(subsystem, "subsystem must not be null");
        switch (dialect) {
            case SQLITE, MYSQL, POSTGRES -> {}
            case H2, GENERIC ->
                throw new IllegalArgumentException("Unsupported SQL dialect: " + dialect + ". Skyblock " + subsystem
                        + " supports SQLite, MariaDB (upstream MYSQL), and PostgreSQL.");
        }
    }
}
