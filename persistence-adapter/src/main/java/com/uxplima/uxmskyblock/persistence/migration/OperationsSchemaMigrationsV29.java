package com.uxplima.uxmskyblock.persistence.migration;

import static com.uxplima.uxmskyblock.persistence.migration.SkyblockMigrations.V29_DESCRIPTION;

import com.uxplima.uxmlib.storage.migration.Migration;
import com.uxplima.uxmlib.storage.sql.Dialect;

final class OperationsSchemaMigrationsV29 {

    private OperationsSchemaMigrationsV29() {}

    static Migration migration(Dialect dialect) {
        return switch (dialect) {
            case SQLITE -> new Migration(29, V29_DESCRIPTION, """
                    ALTER TABLE player_anti_abuse_records
                        ADD COLUMN inventory_purge_owed BOOLEAN NOT NULL DEFAULT 0;
                    """);
            case MYSQL, POSTGRES -> new Migration(29, V29_DESCRIPTION, """
                    ALTER TABLE player_anti_abuse_records
                        ADD COLUMN inventory_purge_owed BOOLEAN NOT NULL DEFAULT FALSE;
                    """);
            case H2, GENERIC -> throw new IllegalArgumentException("Unsupported dialect for migration V29: " + dialect);
        };
    }
}
