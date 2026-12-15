package com.uxplima.uxmskyblock.persistence.chunkblock;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

record ChunkScope(String claims, String payments, @Nullable String dimension) {

    static final ChunkScope OVERWORLD =
            new ChunkScope("chunkblock_territory_claims", "chunkblock_chunk_payments", null);

    ChunkScope {
        Objects.requireNonNull(claims, "claims must not be null");
        Objects.requireNonNull(payments, "payments must not be null");
    }

    static ChunkScope of(String dimension) {
        if (dimension.isBlank()) {
            throw new IllegalArgumentException("a dimension has a key");
        }
        return new ChunkScope("chunkblock_dimension_claims", "chunkblock_dimension_payments", dimension);
    }

    String and() {
        return dimension == null ? "" : " AND dimension = ?";
    }

    String where() {
        return dimension == null ? "" : " WHERE dimension = ?";
    }

    String column() {
        return dimension == null ? "" : ", dimension";
    }

    String value() {
        return dimension == null ? "" : ", ?";
    }

    void bind(PreparedStatement ps, int index) throws SQLException {
        if (dimension != null) {
            ps.setString(index, dimension);
        }
    }
}
