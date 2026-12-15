package com.uxplima.uxmskyblock.core.application.event;

import com.uxplima.uxmskyblock.core.domain.event.OutboxEventRecord;

@FunctionalInterface
public interface StreamEventHandler {

    void onEvent(OutboxEventRecord event, Runnable acknowledge) throws Exception;
}
