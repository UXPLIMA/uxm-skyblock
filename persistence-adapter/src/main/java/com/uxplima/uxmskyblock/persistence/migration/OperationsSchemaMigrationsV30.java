package com.uxplima.uxmskyblock.persistence.migration;

import static com.uxplima.uxmskyblock.persistence.migration.SkyblockMigrations.V30_DESCRIPTION;

import com.uxplima.uxmlib.storage.migration.Migration;
import com.uxplima.uxmlib.storage.sql.Dialect;

final class OperationsSchemaMigrationsV30 {

    private OperationsSchemaMigrationsV30() {}

    static Migration migration(Dialect dialect) {
        return switch (dialect) {
            case SQLITE, MYSQL, POSTGRES -> new Migration(30, V30_DESCRIPTION, """
                    ALTER TABLE island_bankruptcies
                        ADD COLUMN upkeep_period BIGINT NOT NULL DEFAULT -1;
                    """);
            case H2, GENERIC -> throw new IllegalArgumentException("Unsupported dialect for migration V30: " + dialect);
        };
    }
}
