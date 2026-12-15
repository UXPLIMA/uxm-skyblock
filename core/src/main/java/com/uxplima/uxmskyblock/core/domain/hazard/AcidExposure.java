package com.uxplima.uxmskyblock.core.domain.hazard;

public record AcidExposure(boolean inWater, boolean rainedOn, boolean helmet, boolean waterProtected) {

    public static final AcidExposure NONE = new AcidExposure(false, false, false, false);
}
