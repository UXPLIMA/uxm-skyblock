package com.uxplima.uxmskyblock.core.application.notification;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.message.MessagePayload;
import com.uxplima.uxmskyblock.core.domain.notification.Notification;
import com.uxplima.uxmskyblock.core.domain.notification.NotificationCategory;
import org.jspecify.annotations.Nullable;

public final class NotificationService {

    private final NotificationStoragePort storagePort;

    public NotificationService(NotificationStoragePort storagePort) {
        this.storagePort = Objects.requireNonNull(storagePort, "storagePort must not be null");
    }

    public Notification dispatchNotification(
            ProfileId recipientProfileId,
            NotificationCategory category,
            String payloadTypeId,
            int payloadSchemaVersion,
            String payloadData,
            @Nullable Instant expiresAt) {

        Objects.requireNonNull(recipientProfileId, "recipientProfileId must not be null");
        Objects.requireNonNull(category, "category must not be null");
        Objects.requireNonNull(payloadTypeId, "payloadTypeId must not be null");
        Objects.requireNonNull(payloadData, "payloadData must not be null");

        Notification notification = new Notification(
                UUID.randomUUID(),
                recipientProfileId,
                category,
                payloadTypeId,
                payloadSchemaVersion,
                payloadData,
                false,
                null,
                expiresAt,
                Instant.now());

        storagePort.saveNotification(notification);
        return notification;
    }

    public Notification notify(
            ProfileId recipientProfileId,
            NotificationCategory category,
            String messageKey,
            Map<String, String> values,
            @Nullable Instant expiresAt) {
        Objects.requireNonNull(messageKey, "messageKey must not be null");
        Objects.requireNonNull(values, "values must not be null");
        return dispatchNotification(
                recipientProfileId, category, messageKey, 1, MessagePayload.pack(values), expiresAt);
    }

    public int purgeRead(Instant before) {
        Objects.requireNonNull(before, "before must not be null");
        return storagePort.purgeReadBefore(before);
    }

    public List<Notification> drainPendingNotifications(ProfileId recipientProfileId) {
        Objects.requireNonNull(recipientProfileId, "recipientProfileId must not be null");
        List<Notification> pending = storagePort.findPendingNotifications(recipientProfileId);
        if (!pending.isEmpty()) {
            storagePort.markAllAsRead(recipientProfileId, Instant.now());
        }
        return pending;
    }

    public List<Notification> pendingNotifications(ProfileId recipientProfileId) {
        Objects.requireNonNull(recipientProfileId, "recipientProfileId must not be null");
        return storagePort.findPendingNotifications(recipientProfileId);
    }

    public void markDelivered(java.util.Collection<Notification> delivered, Instant readAt) {
        Objects.requireNonNull(delivered, "delivered must not be null");
        Objects.requireNonNull(readAt, "readAt must not be null");
        for (Notification notification : delivered) {
            storagePort.markAsRead(notification.notificationId(), readAt);
        }
    }

    public int getUnreadCount(ProfileId recipientProfileId) {
        Objects.requireNonNull(recipientProfileId, "recipientProfileId must not be null");
        return storagePort.countUnread(recipientProfileId);
    }
}
