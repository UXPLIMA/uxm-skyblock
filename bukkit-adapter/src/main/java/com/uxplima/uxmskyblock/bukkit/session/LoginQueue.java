package com.uxplima.uxmskyblock.bukkit.session;

import java.time.Duration;
import java.util.Objects;
import java.util.function.LongSupplier;

import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.session.SessionLease;

final class LoginQueue {

    @FunctionalInterface
    interface Retry {
        void retry(Player player, long queuedAt, boolean told);
    }

    private final SchedulerPort schedulerPort;
    private final Messages messages;
    private final LongSupplier nanoClock;
    private final Retry retry;

    LoginQueue(SchedulerPort schedulerPort, Messages messages, LongSupplier nanoClock, Retry retry) {
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock");
        this.retry = Objects.requireNonNull(retry, "retry");
    }

    static final Duration LOGIN_WAIT = SessionLease.HANDOFF.plus(SessionLease.SAFETY_MARGIN);

    static final Duration LOGIN_RETRY = Duration.ofSeconds(1);

    void waitOrRefuse(Player player, long queuedAt, boolean told) {
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());
        if (!player.isOnline()) {
            return;
        }
        if (nanoClock.getAsLong() - queuedAt >= LOGIN_WAIT.toNanos()) {
            schedulerPort.onEntity(playerUuid, () -> {
                if (player.isOnline()) {
                    player.kick(messages.render(player, "session.authority_refused"));
                }
            });
            return;
        }
        if (!told) {
            schedulerPort.onEntity(playerUuid, () -> {
                if (player.isOnline()) {
                    messages.send(player, "session.waiting_elsewhere");
                }
            });
        }
        schedulerPort.asyncAfter(LOGIN_RETRY, () -> {
            if (player.isOnline()) {
                retry.retry(player, queuedAt, true);
            }
        });
    }
}
