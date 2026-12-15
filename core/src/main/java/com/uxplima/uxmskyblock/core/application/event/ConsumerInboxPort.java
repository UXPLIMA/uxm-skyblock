package com.uxplima.uxmskyblock.core.application.event;

import com.uxplima.uxmskyblock.core.domain.event.EventId;

public interface ConsumerInboxPort {

    boolean markProcessedIfAbsent(String consumerName, EventId eventId);

    boolean isProcessed(String consumerName, EventId eventId);

    void forget(String consumerName, EventId eventId);

    int purgeProcessedBefore(java.time.Instant before);
}
