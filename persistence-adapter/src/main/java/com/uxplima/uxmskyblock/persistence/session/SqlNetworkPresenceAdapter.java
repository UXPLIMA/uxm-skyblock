package com.uxplima.uxmskyblock.persistence.session;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

import javax.sql.DataSource;

import com.uxplima.uxmskyblock.core.application.session.NetworkPresencePort;

public final class SqlNetworkPresenceAdapter implements NetworkPresencePort {

    private final DataSource dataSource;

    public SqlNetworkPresenceAdapter(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource must not be null");
    }

    @Override
    public int online() {
        try (Connection conn = dataSource.getConnection();
                PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM player_sessions"
                        + " WHERE state IN ('ACTIVE', 'DRAINING', 'HANDOFF_READY', 'RECOVERING')"
                        + " AND lease_expires_at >= CURRENT_TIMESTAMP");
                ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Could not count the players on the network", e);
        }
    }
}
