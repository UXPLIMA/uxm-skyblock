package com.uxplima.uxmskyblock.core.domain.reward;

public class RewardGrantAlreadyClaimedException extends RuntimeException {

    public RewardGrantAlreadyClaimedException(String message) {
        super(message);
    }
}
