package com.uxplima.uxmskyblock.core.domain.island;

public record IslandAuthoritySweep(int renewed, int takenOver, int acquired) {

    public static final IslandAuthoritySweep NOTHING = new IslandAuthoritySweep(0, 0, 0);

    public IslandAuthoritySweep {
        if (renewed < 0 || takenOver < 0 || acquired < 0) {
            throw new IllegalArgumentException(
                    "a sweep cannot count backwards: " + renewed + ", " + takenOver + ", " + acquired);
        }
    }

    public boolean touchedAnything() {
        return renewed + takenOver + acquired > 0;
    }

    public int total() {
        return renewed + takenOver + acquired;
    }
}
