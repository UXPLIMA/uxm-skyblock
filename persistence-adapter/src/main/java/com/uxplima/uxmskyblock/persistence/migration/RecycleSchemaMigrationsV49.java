package com.uxplima.uxmskyblock.persistence.migration;

import static com.uxplima.uxmskyblock.persistence.migration.SkyblockMigrations.V49_DESCRIPTION;

import com.uxplima.uxmlib.storage.migration.Migration;
import com.uxplima.uxmlib.storage.sql.Dialect;

final class RecycleSchemaMigrationsV49 {

    private RecycleSchemaMigrationsV49() {}

    static Migration migration(Dialect dialect) {
        return switch (dialect) {
            case SQLITE, MYSQL, POSTGRES -> new Migration(49, V49_DESCRIPTION, """
                    CREATE TABLE island_footprints (
                        island_id VARCHAR(36) NOT NULL,
                        world_name VARCHAR(64) NOT NULL,
                        center_x INT NOT NULL,
                        center_z INT NOT NULL,
                        radius INT NOT NULL,
                        PRIMARY KEY (island_id, world_name, center_x, center_z)
                    );
                    """);
            case H2, GENERIC -> throw new IllegalArgumentException("Unsupported dialect for migration V49: " + dialect);
        };
    }
}
