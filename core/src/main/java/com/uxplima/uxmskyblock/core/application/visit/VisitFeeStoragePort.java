package com.uxplima.uxmskyblock.core.application.visit;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface VisitFeeStoragePort {

    long feeOf(IslandId island);

    void setFee(IslandId island, long minorUnits);
}
