package com.uxplima.uxmskyblock.persistence.migration;

import static com.uxplima.uxmskyblock.persistence.migration.SkyblockMigrations.V31_DESCRIPTION;

import com.uxplima.uxmlib.storage.migration.Migration;
import com.uxplima.uxmlib.storage.sql.Dialect;

final class OperationsSchemaMigrationsV31 {

    private OperationsSchemaMigrationsV31() {}

    static Migration migration(Dialect dialect) {
        return switch (dialect) {
            case POSTGRES -> new Migration(31, V31_DESCRIPTION, """
                    ALTER TABLE player_accounts
                        ALTER CONSTRAINT fk_player_accounts_active_profile DEFERRABLE INITIALLY IMMEDIATE;
                    """);
            case SQLITE, MYSQL -> new Migration(31, V31_DESCRIPTION, "SELECT 1;");
            case H2, GENERIC -> throw new IllegalArgumentException("Unsupported dialect for migration V31: " + dialect);
        };
    }
}
