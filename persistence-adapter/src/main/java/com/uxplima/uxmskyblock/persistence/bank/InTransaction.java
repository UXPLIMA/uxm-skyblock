package com.uxplima.uxmskyblock.persistence.bank;

import java.sql.Connection;
import java.sql.SQLException;

@FunctionalInterface
public interface InTransaction {

    boolean apply(Connection connection) throws SQLException;
}
