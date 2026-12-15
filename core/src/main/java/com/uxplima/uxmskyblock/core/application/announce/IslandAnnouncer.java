package com.uxplima.uxmskyblock.core.application.announce;

import java.util.Map;

import com.uxplima.uxmskyblock.core.domain.leaderboard.LeaderboardEntry;

public interface IslandAnnouncer {

    void notifyAlliance(String allianceName, String action, String actorName, String targetName);

    void notifyAdminAudit(String eventType, String severity, String description, Map<String, String> details);

    void notifyLeaderboard(String metricName, java.util.List<LeaderboardEntry> topEntries);
}
