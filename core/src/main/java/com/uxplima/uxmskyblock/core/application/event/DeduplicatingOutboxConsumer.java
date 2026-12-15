package com.uxplima.uxmskyblock.core.application.event;

import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.domain.event.OutboxEventRecord;

public final class DeduplicatingOutboxConsumer implements OutboxEventConsumer {

    private static final Logger LOGGER = Logger.getLogger(DeduplicatingOutboxConsumer.class.getName());

    private final String consumerName;
    private final ConsumerInboxPort inboxPort;
    private final OutboxEventConsumer delegate;

    public DeduplicatingOutboxConsumer(String consumerName, ConsumerInboxPort inboxPort, OutboxEventConsumer delegate) {
        this.consumerName = Objects.requireNonNull(consumerName, "consumerName must not be null");
        this.inboxPort = Objects.requireNonNull(inboxPort, "inboxPort must not be null");
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
    }

    @Override
    public void consume(OutboxEventRecord event) throws Exception {
        Objects.requireNonNull(event, "event must not be null");

        if (!inboxPort.markProcessedIfAbsent(consumerName, event.eventId())) {
            LOGGER.fine(() -> "Event " + event.eventId() + " was already handled by " + consumerName + ".");
            return;
        }

        try {
            delegate.consume(event);
        } catch (Exception e) {
            takeTheMarkBack(event);
            throw e;
        }
    }

    private void takeTheMarkBack(OutboxEventRecord event) {
        try {
            inboxPort.forget(consumerName, event.eventId());
        } catch (RuntimeException e) {
            LOGGER.log(
                    Level.SEVERE,
                    e,
                    () -> "Event " + event.eventId() + " failed in " + consumerName + " and its inbox mark could "
                            + "not be taken back, so a retry of it will be read as a duplicate.");
        }
    }
}
