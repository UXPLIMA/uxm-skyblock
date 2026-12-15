package com.uxplima.uxmskyblock.core.domain.stranger;

public record ClaimGrowth(int perMember, int maxRadius) {

    public static final ClaimGrowth SHIPPED = new ClaimGrowth(8, 200);

    public ClaimGrowth {
        if (perMember < 0 || maxRadius < 1) {
            throw new IllegalArgumentException("per-member must not be negative and max-radius must be above 0");
        }
    }

    public int radius(int base, int members) {
        long grown = (long) base + (long) perMember * Math.max(0, members - 1);
        return (int) Math.max(1, Math.min(Math.max(base, maxRadius), grown));
    }
}
