package com.uxplima.uxmskyblock.core.application.visit;

import java.util.Objects;

import com.uxplima.uxmskyblock.core.application.island.IslandAccessService;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandPermission;

public final class IslandVisitFeeService {

    private final VisitFeeStoragePort storage;
    private final IslandAccessService access;

    public IslandVisitFeeService(VisitFeeStoragePort storage, IslandAccessService access) {
        this.storage = Objects.requireNonNull(storage, "storage must not be null");
        this.access = Objects.requireNonNull(access, "access must not be null");
    }

    public long feeOf(IslandId island) {
        return storage.feeOf(Objects.requireNonNull(island, "island must not be null"));
    }

    public void setFee(Island island, ProfileId actor, long minorUnits, long most) {
        Objects.requireNonNull(island, "island must not be null");
        Objects.requireNonNull(actor, "actor must not be null");
        if (!access.checkPermission(island, actor, IslandPermission.SETTINGS_MODIFY)) {
            throw new SecurityException("Profile " + actor + " may not set the visit fee of island " + island.id());
        }
        if (minorUnits < 0 || minorUnits > most) {
            throw new VisitFeeOutOfRangeException(minorUnits, Math.max(0, most));
        }
        storage.setFee(island.id(), minorUnits);
    }
}
