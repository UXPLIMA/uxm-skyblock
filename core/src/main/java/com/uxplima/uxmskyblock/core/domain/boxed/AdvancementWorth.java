package com.uxplima.uxmskyblock.core.domain.boxed;

public record AdvancementWorth(boolean byDepth, int root, int recipes, int hidden) {

    public static final AdvancementWorth SHIPPED = new AdvancementWorth(true, 0, 0, 0);

    public AdvancementWorth {
        if (root < 0 || recipes < 0 || hidden < 0) {
            throw new IllegalArgumentException("an advancement pushes the box out by 0 or more blocks");
        }
    }

    public static AdvancementWorth flat(int each) {
        return new AdvancementWorth(false, each, each, each);
    }
}
