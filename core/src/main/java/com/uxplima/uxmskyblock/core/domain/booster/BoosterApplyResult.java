package com.uxplima.uxmskyblock.core.domain.booster;

import java.time.Duration;
import java.util.Objects;

public sealed interface BoosterApplyResult {

    record Success(IslandBooster booster, double effectiveMultiplier, Duration remainingDuration)
            implements BoosterApplyResult {
        public Success {
            Objects.requireNonNull(booster, "booster must not be null");
            Objects.requireNonNull(remainingDuration, "remainingDuration must not be null");
        }
    }

    record DurationExtended(IslandBooster booster, double effectiveMultiplier, Duration totalDuration, boolean capped)
            implements BoosterApplyResult {
        public DurationExtended {
            Objects.requireNonNull(booster, "booster must not be null");
            Objects.requireNonNull(totalDuration, "totalDuration must not be null");
        }
    }

    record MultiplierStacked(
            IslandBooster booster, double effectiveMultiplier, Duration remainingDuration, boolean capped)
            implements BoosterApplyResult {
        public MultiplierStacked {
            Objects.requireNonNull(booster, "booster must not be null");
            Objects.requireNonNull(remainingDuration, "remainingDuration must not be null");
        }
    }

    record Replaced(IslandBooster oldBooster, IslandBooster newBooster) implements BoosterApplyResult {
        public Replaced {
            Objects.requireNonNull(oldBooster, "oldBooster must not be null");
            Objects.requireNonNull(newBooster, "newBooster must not be null");
        }
    }

    record RejectedLowerTier(double currentMultiplier, double attemptedMultiplier) implements BoosterApplyResult {}

    record CategoryDisabled(BoosterCategory category) implements BoosterApplyResult {
        public CategoryDisabled {
            Objects.requireNonNull(category, "category must not be null");
        }
    }
}
