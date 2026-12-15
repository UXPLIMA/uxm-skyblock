package com.uxplima.uxmskyblock.core.application.recycle;

import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;

public interface IslandBackupPort {

    String createPreDeletionBackup(Island island, IslandLocation location);
}
