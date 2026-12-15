package com.uxplima.uxmskyblock.core.application.tradewinds;

public record Standing(long step, int percent, int maxSteps) {

    public static final Standing NONE = new Standing(1, 0, 0);

    public Standing {
        if (step < 1) {
            throw new IllegalArgumentException("a step of standing is at least 1");
        }
        if (percent < 0 || percent > 50) {
            throw new IllegalArgumentException("a step moves a price from 0 to 50 percent");
        }
        if (maxSteps < 0 || (long) maxSteps * percent > 50) {
            throw new IllegalArgumentException("all steps together move a price by at most 50 percent");
        }
    }

    public int steps(long standing) {
        return (int) Math.min(maxSteps, Math.max(0, standing) / step);
    }

    public long pays(Port.Good good, long standing) {
        long moved = good.pays() * percent * steps(standing) / 100L;
        return good.pays() + (good.sold() ? Math.min(moved, spread(good) / 4) : moved);
    }

    public long asks(Port.Good good, long standing) {
        long moved = good.asks() * percent * steps(standing) / 100L;
        return good.asks() - (good.bought() ? Math.min(moved, spread(good) / 4) : moved);
    }

    private static long spread(Port.Good good) {
        return good.asks() - good.pays();
    }
}
