package com.uxplima.uxmskyblock.core.domain.mission;

import java.util.Objects;

public record MissionLine(MissionTriggerType triggerType, String targetFilter, long requiredAmount) {

    public MissionLine {
        Objects.requireNonNull(triggerType, "triggerType must not be null");
        targetFilter = targetFilter == null ? "" : targetFilter.trim();
        if (requiredAmount <= 0) {
            throw new IllegalArgumentException("requiredAmount must be positive: " + requiredAmount);
        }
        if (triggerType == MissionTriggerType.LINES || triggerType == MissionTriggerType.ITEM_SUBMIT) {
            throw new IllegalArgumentException("A line cannot count " + triggerType);
        }
    }

    public static MissionId idOf(MissionId mission, int number) {
        return MissionId.of(mission.value() + "#" + number);
    }
}
