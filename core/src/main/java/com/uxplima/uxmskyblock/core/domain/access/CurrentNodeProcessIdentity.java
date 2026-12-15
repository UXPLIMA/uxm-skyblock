package com.uxplima.uxmskyblock.core.domain.access;

import java.util.Objects;
import java.util.UUID;

public record CurrentNodeProcessIdentity(String nodeId, String processGenerationId) {

    public CurrentNodeProcessIdentity {
        Objects.requireNonNull(nodeId, "nodeId must not be null");
        Objects.requireNonNull(processGenerationId, "processGenerationId must not be null");
    }

    public static CurrentNodeProcessIdentity create(String nodeId) {
        return new CurrentNodeProcessIdentity(nodeId, UUID.randomUUID().toString());
    }
}
