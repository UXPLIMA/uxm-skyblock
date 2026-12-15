package com.uxplima.uxmskyblock.core.domain.home;

@FunctionalInterface
public interface HomeLimitPolicy {

    int maxHomesFor(int allowance);

    static HomeLimitPolicy defaultPolicy() {
        return allowance -> Math.max(1, allowance);
    }
}
