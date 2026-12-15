package com.uxplima.uxmskyblock.core.application.gamemode;

import java.util.concurrent.CompletableFuture;

public interface CreationActionProvider<C> {

    String actionId();

    void apply(C context);

    default CompletableFuture<Void> applyThen(C context) {
        apply(context);
        return CompletableFuture.completedFuture(null);
    }

    default java.util.List<CreationReach> reach(C context) {
        return java.util.List.of();
    }
}
