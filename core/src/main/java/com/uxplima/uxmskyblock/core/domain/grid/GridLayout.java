package com.uxplima.uxmskyblock.core.domain.grid;

public record GridLayout(int spacing, int radius, int below, int above) {

    public static final GridLayout SHIPPED = new GridLayout(4, 48, 64, 32);

    public GridLayout {
        if (spacing < 2 || spacing > 16) {
            throw new IllegalArgumentException("the grid's spacing is between 2 and 16: " + spacing);
        }
        if (radius < spacing || below < 0 || above < 0) {
            throw new IllegalArgumentException("the grid reaches at least one step sideways");
        }
    }

    public boolean isNode(int dx, int dy, int dz) {
        return Math.floorMod(dx, spacing) == 0
                && Math.floorMod(dy, spacing) == 0
                && Math.floorMod(dz, spacing) == 0
                && Math.abs(dx) <= radius
                && Math.abs(dz) <= radius
                && dy >= -below
                && dy <= above;
    }

    public int alignUp(int from) {
        return from + Math.floorMod(-from, spacing);
    }
}
