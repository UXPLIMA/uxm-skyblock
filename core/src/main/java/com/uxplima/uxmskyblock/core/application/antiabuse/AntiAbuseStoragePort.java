package com.uxplima.uxmskyblock.core.application.antiabuse;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.antiabuse.IslandQuarantineRecord;
import com.uxplima.uxmskyblock.core.domain.antiabuse.PlayerAntiAbuseRecord;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;

public interface AntiAbuseStoragePort {

    Optional<PlayerAntiAbuseRecord> findRecord(PlayerUuid playerUuid);

    void saveRecord(PlayerAntiAbuseRecord record);

    Optional<IslandQuarantineRecord> findQuarantine(IslandId islandId);

    void saveQuarantine(IslandQuarantineRecord record);

    void deleteQuarantine(IslandId islandId);

    Map<IslandId, IslandQuarantineRecord> loadActiveQuarantines(Instant now);
}
