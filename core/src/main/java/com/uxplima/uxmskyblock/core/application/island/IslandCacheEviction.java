package com.uxplima.uxmskyblock.core.application.island;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class IslandCacheEviction {

    private static final Logger LOGGER = Logger.getLogger(IslandCacheEviction.class.getName());

    private final List<Consumer<IslandId>> forgetters = new CopyOnWriteArrayList<>();

    public void whenForgotten(Consumer<IslandId> forgetter) {
        forgetters.add(Objects.requireNonNull(forgetter, "forgetter must not be null"));
    }

    public void forget(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        for (Consumer<IslandId> forgetter : forgetters) {
            try {
                forgetter.accept(islandId);
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, e, () -> "One cache would not forget the island " + islandId);
            }
        }
    }

    public int registered() {
        return forgetters.size();
    }
}
