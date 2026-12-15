package com.uxplima.uxmskyblock.persistence.migration;

import java.util.ArrayList;
import java.util.List;

import com.uxplima.uxmlib.storage.migration.Migration;
import com.uxplima.uxmlib.storage.sql.Dialect;

final class CoreSchemaMigrations {

    private CoreSchemaMigrations() {}

    static List<Migration> migrations(Dialect dialect) {
        List<Migration> list = new ArrayList<>(12);
        list.addAll(CoreSchemaMigrationsV1ToV4.migrations(dialect));
        list.addAll(CoreSchemaMigrationsV5ToV6.migrations(dialect));
        list.addAll(CoreSchemaMigrationsV7ToV9.migrations(dialect));
        list.addAll(CoreSchemaMigrationsV10ToV12.migrations(dialect));
        return List.copyOf(list);
    }
}
