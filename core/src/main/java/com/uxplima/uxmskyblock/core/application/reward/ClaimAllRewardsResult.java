package com.uxplima.uxmskyblock.core.application.reward;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public record ClaimAllRewardsResult(
        int totalProcessed, int successfullyClaimed, int failedOrIncomplete, List<ClaimRewardResult> results) {

    public ClaimAllRewardsResult {
        Objects.requireNonNull(results, "results must not be null");
        results = Collections.unmodifiableList(new ArrayList<>(results));
    }
}
