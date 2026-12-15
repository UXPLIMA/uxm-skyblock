package com.uxplima.uxmskyblock.core.domain.shop;

public record PricingCurve(long basePrice, long floorPrice, long ceilingPrice, double elasticity, long stockBaseline) {

    public PricingCurve {
        if (basePrice <= 0) {
            throw new IllegalArgumentException("basePrice must be positive: " + basePrice);
        }
        if (floorPrice <= 0 || floorPrice > basePrice) {
            throw new IllegalArgumentException(
                    "floorPrice must be positive and <= basePrice: floor=" + floorPrice + ", base=" + basePrice);
        }
        if (ceilingPrice < basePrice) {
            throw new IllegalArgumentException(
                    "ceilingPrice must be >= basePrice: ceiling=" + ceilingPrice + ", base=" + basePrice);
        }
        if (elasticity <= 0.0) {
            throw new IllegalArgumentException("elasticity must be positive: " + elasticity);
        }
        if (stockBaseline <= 0) {
            throw new IllegalArgumentException("stockBaseline must be positive: " + stockBaseline);
        }
    }

    public long calculateTargetPrice(long supply, long demand) {
        double deltaVolume = (double) (demand - supply);
        double ratio = deltaVolume / (double) stockBaseline;
        double multiplier = 1.0 + (elasticity * ratio);
        double rawTarget = (double) basePrice * multiplier;
        long rounded = Math.round(rawTarget);

        if (rounded < floorPrice) {
            return floorPrice;
        }
        if (rounded > ceilingPrice) {
            return ceilingPrice;
        }
        return rounded;
    }

    public static long applyDamping(long previousPrice, long targetPrice, double dampingFactor) {
        if (dampingFactor <= 0.0 || dampingFactor >= 1.0) {
            return targetPrice;
        }
        double delta = (double) (targetPrice - previousPrice);
        return previousPrice + Math.round(delta * dampingFactor);
    }
}
