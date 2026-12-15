package com.uxplima.uxmskyblock.bukkit.command;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.application.activity.ActivityFeedService;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityEventType;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityVisibility;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import org.jspecify.annotations.Nullable;

public final class IslandActivityLog {

    private static final Logger LOGGER = Logger.getLogger(IslandActivityLog.class.getName());

    private volatile @Nullable ActivityFeedService service;

    public void useService(@Nullable ActivityFeedService service) {
        this.service = service;
    }

    public boolean isWriting() {
        return service != null;
    }

    public void record(
            IslandId islandId,
            @Nullable ProfileId actorProfileId,
            ActivityEventType eventType,
            ActivityVisibility visibility,
            String messageKey,
            Map<String, String> values) {
        ActivityFeedService writing = this.service;
        if (writing == null) {
            return;
        }
        try {
            writing.record(islandId.value().toString(), actorProfileId, eventType, visibility, messageKey, values);
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, e, () -> "Writing a " + eventType + " line on island " + islandId + " failed.");
        }
    }

    public void recordForMembers(
            IslandId islandId,
            @Nullable ProfileId actorProfileId,
            ActivityEventType eventType,
            String messageKey,
            Map<String, String> values) {
        record(islandId, actorProfileId, eventType, ActivityVisibility.MEMBERS_ONLY, messageKey, values);
    }
}
