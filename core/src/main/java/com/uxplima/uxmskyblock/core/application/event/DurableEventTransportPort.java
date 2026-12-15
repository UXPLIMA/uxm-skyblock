package com.uxplima.uxmskyblock.core.application.event;

import com.uxplima.uxmskyblock.core.domain.event.OutboxEventRecord;

public interface DurableEventTransportPort extends AutoCloseable {

    void publish(String streamKey, OutboxEventRecord event);

    AutoCloseable subscribe(String streamKey, String consumerGroup, String consumerName, StreamEventHandler handler);

    @Override
    default void close() {}
}
