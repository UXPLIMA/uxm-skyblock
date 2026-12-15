package com.uxplima.uxmskyblock.persistence.sql;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;

public final class UniqueViolations {

    private UniqueViolations() {
        throw new UnsupportedOperationException("UniqueViolations is a check, not a thing to hold.");
    }

    public static boolean isUniqueViolation(SQLException e) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLIntegrityConstraintViolationException) {
                return true;
            }
            if (cause instanceof SQLException sql) {
                String state = sql.getSQLState();
                if (state != null && state.startsWith("23")) {
                    return true;
                }
                if (sql.getErrorCode() == 19) {
                    return true;
                }
            }
        }
        return false;
    }
}
