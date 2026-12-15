package com.uxplima.uxmskyblock.core.domain.warp;

public class InvalidWarpNameException extends IllegalArgumentException {

    public InvalidWarpNameException(String name) {
        super("Warp name must be 1-32 alphanumeric characters, dashes, or underscores: '" + name + "'");
    }
}
