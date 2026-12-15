package com.uxplima.uxmskyblock.persistence.chunkblock;

import java.sql.SQLException;

public final class SqlConstraint {

    private SqlConstraint() {}

    public static boolean violated(SQLException e) {
        String state = e.getSQLState();
        return (state != null && state.startsWith("23")) || (state == null && e.getErrorCode() == 19);
    }
}
