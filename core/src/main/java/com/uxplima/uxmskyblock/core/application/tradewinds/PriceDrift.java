package com.uxplima.uxmskyblock.core.application.tradewinds;

import java.time.Duration;
import java.util.Objects;

public record PriceDrift(double perItem, double floor, double ceiling, Duration halfLife) {

    private static final double ROUNDING = 1e-9;

    public static final PriceDrift NONE = new PriceDrift(0, 1, 1, Duration.ofHours(1));

    public PriceDrift {
        Objects.requireNonNull(halfLife, "halfLife");
        if (!(perItem >= 0 && perItem <= 1)) {
            throw new IllegalArgumentException("one item moves a price by a share from 0 to 1: " + perItem);
        }
        if (!(floor > 0 && floor <= 1)) {
            throw new IllegalArgumentException("the floor is a share above 0, at most 1: " + floor);
        }
        if (!(ceiling >= 1 && ceiling <= 10)) {
            throw new IllegalArgumentException("the ceiling is a share from 1 to 10: " + ceiling);
        }
        if (halfLife.isNegative() || halfLife.isZero()) {
            throw new IllegalArgumentException("the push fades over a time above nothing: " + halfLife);
        }
    }

    public boolean moves() {
        return perItem > 0 && (floor < 1 || ceiling > 1);
    }

    public double faded(double pressure, Duration elapsed) {
        if (elapsed.isNegative() || elapsed.isZero()) {
            return pressure;
        }
        return pressure * Math.pow(0.5, (double) elapsed.toMillis() / halfLife.toMillis());
    }

    public double factor(double pressure) {
        return Math.max(floor, Math.min(ceiling, 1 - perItem * pressure));
    }

    public Port.Good priced(Port.Good good, double pressure) {
        double sold = factor(pressure + good.lot());
        double bought = factor(pressure - good.lot());
        if (sold == 1 && bought == 1) {
            return good;
        }
        long pays = good.pays() == 0 ? 0 : Math.max(1, (long) Math.floor(good.pays() * sold + ROUNDING));
        long asks = good.asks() == 0 ? 0 : Math.max(pays + 1, (long) Math.ceil(good.asks() * bought - ROUNDING));
        return new Port.Good(good.item(), good.lot(), pays, good.asks() == 0 ? 0 : asks);
    }
}
