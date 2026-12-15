package com.uxplima.uxmskyblock.persistence.sql;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

import com.uxplima.uxmlib.storage.sql.Dialect;

public final class DialectTransactions {

    private final Dialect dialect;

    public DialectTransactions(Dialect dialect) {
        this.dialect = Objects.requireNonNull(dialect, "dialect must not be null");
    }

    public void begin(Connection connection) throws SQLException {
        if (dialect == Dialect.SQLITE) {
            execute(connection, "BEGIN IMMEDIATE");
        } else {
            connection.setAutoCommit(false);
        }
    }

    public void commit(Connection connection) throws SQLException {
        if (dialect == Dialect.SQLITE) {
            execute(connection, "COMMIT");
        } else {
            connection.commit();
        }
    }

    public void rollbackQuietly(Connection connection) {
        try {
            if (dialect == Dialect.SQLITE) {
                execute(connection, "ROLLBACK");
            } else {
                connection.rollback();
            }
        } catch (SQLException ignored) {
            // ignored
        }
    }

    public void resetAutoCommitQuietly(Connection connection, boolean autoCommit) {
        try {
            if (dialect != Dialect.SQLITE) {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException ignored) {
            // ignored
        }
    }

    private static void execute(Connection connection, String statement) throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(statement);
        }
    }
}
