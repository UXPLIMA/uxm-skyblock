package com.uxplima.uxmskyblock.bukkit.notification;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.entity.Player;
import org.bukkit.event.Listener;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator;
import com.uxplima.uxmskyblock.core.application.notification.NotificationService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.message.MessagePayload;
import com.uxplima.uxmskyblock.core.domain.notification.Notification;
import org.jspecify.annotations.Nullable;

public final class IslandNotificationListener implements Listener {

    private final NotificationService notificationService;
    private final SchedulerPort schedulerPort;
    private final Messages messages;
    private final @Nullable PlayerSessionCoordinator sessionCoordinator;

    public IslandNotificationListener(
            NotificationService notificationService,
            SchedulerPort schedulerPort,
            Messages messages,
            @Nullable PlayerSessionCoordinator sessionCoordinator) {
        this.notificationService = Objects.requireNonNull(notificationService, "notificationService must not be null");
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.sessionCoordinator = sessionCoordinator;
    }

    public void onSessionActive(Player player) {
        deliverTo(player);
    }

    public void deliverTo(Player player) {
        Optional<ProfileId> optProfile = activeProfile(player);
        if (optProfile.isEmpty()) {
            return;
        }
        ProfileId profileId = optProfile.get();
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());

        schedulerPort.async(() -> {
            List<Notification> pending = notificationService.pendingNotifications(profileId);
            if (pending.isEmpty()) {
                return;
            }
            schedulerPort.onEntity(playerUuid, () -> {
                if (!player.isOnline()) {
                    return;
                }
                messages.send(
                        player, "notification.header", Placeholder.unparsed("count", Integer.toString(pending.size())));
                for (Notification notification : pending) {
                    sendOne(player, notification);
                }
                schedulerPort.async(() -> notificationService.markDelivered(pending, java.time.Instant.now()));
            });
        });
    }

    private void sendOne(Player player, Notification notification) {
        String key = notification.payloadTypeId();
        Map<String, String> values = MessagePayload.unpack(notification.payloadData());
        if (messages.has(key)) {
            List<TagResolver> resolvers = new ArrayList<>(values.size());
            for (Map.Entry<String, String> value : values.entrySet()) {
                resolvers.add(Placeholder.unparsed(value.getKey(), messages.words(player, value.getValue())));
            }
            messages.send(player, key, resolvers.toArray(new TagResolver[0]));
            return;
        }
        messages.send(
                player,
                "notification.entry",
                Placeholder.unparsed(
                        "category",
                        messages.named(
                                player,
                                "notification.categories",
                                notification.category().name(),
                                notification.category().name())),
                Placeholder.unparsed("text", values.getOrDefault("body", notification.payloadData())));
    }

    private Optional<ProfileId> activeProfile(Player player) {
        if (sessionCoordinator == null) {
            return Optional.empty();
        }
        return sessionCoordinator.activeProfile(player.getUniqueId());
    }
}
