package com.uxplima.uxmskyblock.core.domain.stranger;

public record RealmBorder(int margin, int minimum, int maximum, int perPlayer) {

    public static final RealmBorder SHIPPED = new RealmBorder(512, 2048, 29_999_984, 0);

    public RealmBorder(int margin, int minimum, int maximum) {
        this(margin, minimum, maximum, 0);
    }

    public RealmBorder {
        if (margin < 0 || minimum < 1 || maximum < minimum || perPlayer < 0) {
            throw new IllegalArgumentException(
                    "the margin must not be negative, and the minimum must be above 0 and not above the maximum");
        }
    }

    public double size(int reach) {
        return size(reach, 0);
    }

    public double size(int reach, int online) {
        long wanted = 2L * ((long) Math.max(0, reach) + margin) + (long) perPlayer * Math.max(0, online);
        return Math.clamp(wanted, minimum, maximum);
    }

    public boolean byPlayers() {
        return perPlayer > 0;
    }
}
