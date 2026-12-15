package com.uxplima.uxmskyblock.persistence.migration;

import static com.uxplima.uxmskyblock.persistence.migration.SkyblockMigrations.V48_DESCRIPTION;

import com.uxplima.uxmlib.storage.migration.Migration;
import com.uxplima.uxmlib.storage.sql.Dialect;

final class BankSchemaMigrationsV48 {

    private BankSchemaMigrationsV48() {}

    static Migration migration(Dialect dialect) {
        return switch (dialect) {
            case SQLITE, MYSQL, POSTGRES -> new Migration(48, V48_DESCRIPTION, """
                    ALTER TABLE bank_transactions
                        ADD COLUMN bank_version BIGINT NOT NULL DEFAULT 0;
                    CREATE INDEX idx_bank_transactions_island_version ON bank_transactions (island_id, bank_version);
                    """);
            case H2, GENERIC -> throw new IllegalArgumentException("Unsupported dialect for migration V48: " + dialect);
        };
    }
}
