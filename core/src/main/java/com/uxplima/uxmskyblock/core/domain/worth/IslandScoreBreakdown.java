package com.uxplima.uxmskyblock.core.domain.worth;

public record IslandScoreBreakdown(
        long blockScore,
        long spawnerScore,
        long questScore,
        long bankScore,
        long totalScore,
        long calculatedLevel,
        long rawEconomicWorthMinorUnits,
        long dampedEconomicWorthMinorUnits) {

    public IslandScoreBreakdown {
        if (totalScore < 0) {
            throw new IllegalArgumentException("totalScore cannot be negative: " + totalScore);
        }
        if (calculatedLevel < 0) {
            throw new IllegalArgumentException("calculatedLevel cannot be negative: " + calculatedLevel);
        }
        if (rawEconomicWorthMinorUnits < 0) {
            throw new IllegalArgumentException(
                    "rawEconomicWorthMinorUnits cannot be negative: " + rawEconomicWorthMinorUnits);
        }
        if (dampedEconomicWorthMinorUnits < 0) {
            throw new IllegalArgumentException(
                    "dampedEconomicWorthMinorUnits cannot be negative: " + dampedEconomicWorthMinorUnits);
        }
    }

    public static IslandScoreBreakdown zero() {
        return new IslandScoreBreakdown(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L);
    }
}
