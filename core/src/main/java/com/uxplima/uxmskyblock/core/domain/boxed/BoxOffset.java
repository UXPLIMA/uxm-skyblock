package com.uxplima.uxmskyblock.core.domain.boxed;

public record BoxOffset(int dx, int dz) {

    public static final BoxOffset NONE = new BoxOffset(0, 0);

    public int reach() {
        return Math.max(Math.abs(dx), Math.abs(dz));
    }
}
