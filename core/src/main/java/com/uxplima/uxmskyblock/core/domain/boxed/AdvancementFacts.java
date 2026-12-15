package com.uxplima.uxmskyblock.core.domain.boxed;

import java.util.Objects;

public record AdvancementFacts(String key, int depth, boolean shown) {

    public AdvancementFacts {
        Objects.requireNonNull(key, "key must not be null");
        if (depth < 0) {
            throw new IllegalArgumentException("an advancement lies 0 or more steps from its root: " + depth);
        }
    }

    public boolean recipe() {
        int colon = key.indexOf(':');
        return key.startsWith("recipes/", colon + 1);
    }
}
