package com.uxplima.uxmskyblock.core.domain.reward;

public class RewardDeliveryException extends RuntimeException {

    public RewardDeliveryException(String message) {
        super(message);
    }

    public RewardDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
