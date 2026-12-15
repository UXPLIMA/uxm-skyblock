package com.uxplima.uxmskyblock.bukkit.session;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;

final class SessionHooks {

    private static final Logger LOGGER = Logger.getLogger(SessionHooks.class.getName());

    private final List<Consumer<Player>> whenActive = new CopyOnWriteArrayList<>();

    void whenActive(Consumer<Player> hook) {
        whenActive.add(Objects.requireNonNull(hook, "hook"));
    }

    private final List<BiConsumer<Player, ProfileId>> whenLeft = new CopyOnWriteArrayList<>();

    void whenLeft(BiConsumer<Player, ProfileId> hook) {
        whenLeft.add(Objects.requireNonNull(hook, "hook"));
    }

    void runActive(Player player) {
        for (Consumer<Player> hook : whenActive) {
            try {
                hook.accept(player);
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, "A hook on a new session failed for " + player.getName(), e);
            }
        }
    }

    void runLeft(Player player, ProfileId left) {
        for (BiConsumer<Player, ProfileId> hook : whenLeft) {
            try {
                hook.accept(player, left);
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, "A hook on a profile switch failed for " + player.getName(), e);
            }
        }
    }

    private final List<Consumer<Player>> whenStopping = new CopyOnWriteArrayList<>();

    void whenStopping(Consumer<Player> hook) {
        whenStopping.add(Objects.requireNonNull(hook, "hook"));
    }

    void runStopping(Player player) {
        for (Consumer<Player> hook : whenStopping) {
            try {
                hook.accept(player);
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, "A hook on a stop failed for " + player.getName(), e);
            }
        }
    }
}
