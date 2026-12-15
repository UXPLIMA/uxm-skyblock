package com.uxplima.uxmskyblock.core.domain.social;

public class SelfRatingNotAllowedException extends RuntimeException {

    public SelfRatingNotAllowedException(String message) {
        super(message);
    }
}
