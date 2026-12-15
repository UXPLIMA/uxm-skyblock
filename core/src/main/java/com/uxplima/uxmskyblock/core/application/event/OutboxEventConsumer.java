package com.uxplima.uxmskyblock.core.application.event;

import com.uxplima.uxmskyblock.core.domain.event.OutboxEventRecord;

@FunctionalInterface
public interface OutboxEventConsumer {

    void consume(OutboxEventRecord event) throws Exception;
}
