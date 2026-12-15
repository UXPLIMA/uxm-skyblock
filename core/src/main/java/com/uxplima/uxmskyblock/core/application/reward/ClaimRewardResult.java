package com.uxplima.uxmskyblock.core.application.reward;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.reward.RewardGrantId;
import com.uxplima.uxmskyblock.core.domain.reward.RewardGrantState;
import org.jspecify.annotations.Nullable;

public record ClaimRewardResult(
        boolean success,
        RewardGrantId grantId,
        RewardGrantState finalState,
        int committedCount,
        int totalCount,
        @Nullable String failureReason,
        Refusal refusal) {

    public enum Refusal {
        NONE,
        ALREADY_BEING_CLAIMED,
        UNDELIVERED
    }

    public ClaimRewardResult {
        Objects.requireNonNull(grantId, "grantId must not be null");
        Objects.requireNonNull(finalState, "finalState must not be null");
        Objects.requireNonNull(refusal, "refusal must not be null");
    }

    public ClaimRewardResult(
            boolean success,
            RewardGrantId grantId,
            RewardGrantState finalState,
            int committedCount,
            int totalCount,
            @Nullable String failureReason) {
        this(
                success,
                grantId,
                finalState,
                committedCount,
                totalCount,
                failureReason,
                success ? Refusal.NONE : Refusal.UNDELIVERED);
    }

    public static ClaimRewardResult success(RewardGrantId grantId, int totalCount) {
        return new ClaimRewardResult(
                true, grantId, RewardGrantState.CLAIMED, totalCount, totalCount, null, Refusal.NONE);
    }

    public static ClaimRewardResult failure(
            RewardGrantId grantId,
            RewardGrantState finalState,
            int committedCount,
            int totalCount,
            String failureReason) {
        return new ClaimRewardResult(
                false,
                grantId,
                finalState,
                committedCount,
                totalCount,
                Objects.requireNonNull(failureReason, "failureReason must not be null"),
                Refusal.UNDELIVERED);
    }

    public static ClaimRewardResult alreadyBeingClaimed(
            RewardGrantId grantId, RewardGrantState finalState, int totalCount) {
        return new ClaimRewardResult(
                false,
                grantId,
                finalState,
                0,
                totalCount,
                "This reward is already being claimed.",
                Refusal.ALREADY_BEING_CLAIMED);
    }

    public Optional<String> optFailureReason() {
        return Optional.ofNullable(failureReason);
    }
}
