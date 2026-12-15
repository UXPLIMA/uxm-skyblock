package com.uxplima.uxmskyblock.core.application.event;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.event.OutboxClaim;
import com.uxplima.uxmskyblock.core.domain.event.OutboxEventRecord;

public final class TransactionalOutboxDispatcher implements AutoCloseable {

    private static final Logger LOGGER = Logger.getLogger(TransactionalOutboxDispatcher.class.getName());

    private final OutboxPort outboxPort;
    private final SchedulerPort schedulerPort;
    private final String workerId;
    private final Duration leaseDuration;
    private final int batchSize;
    private final Duration pollInterval;
    private final Duration retryBackoff;
    private final int maxRetries;
    public static final Duration DEFAULT_PROCESSED_RETENTION = Duration.ofDays(7);

    public static final Duration DEFAULT_PURGE_INTERVAL = Duration.ofHours(1);

    private final java.util.concurrent.atomic.AtomicReference<ConsumerInboxPort> consumerInbox =
            new java.util.concurrent.atomic.AtomicReference<>(null);

    private final Duration processedRetention;
    private final Duration purgeInterval;
    private final AtomicReference<AutoCloseable> purgeTask = new AtomicReference<>(null);
    private final List<OutboxEventConsumer> consumers = new CopyOnWriteArrayList<>();
    private final AtomicReference<AutoCloseable> pollingTask = new AtomicReference<>(null);
    private final AtomicBoolean running = new AtomicBoolean(false);

    public TransactionalOutboxDispatcher(
            OutboxPort outboxPort,
            SchedulerPort schedulerPort,
            String workerId,
            Duration leaseDuration,
            int batchSize,
            Duration pollInterval,
            Duration retryBackoff,
            int maxRetries,
            Duration processedRetention,
            Duration purgeInterval) {
        this.outboxPort = Objects.requireNonNull(outboxPort, "outboxPort must not be null");
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.workerId = Objects.requireNonNull(workerId, "workerId must not be null");
        this.leaseDuration = Objects.requireNonNull(leaseDuration, "leaseDuration must not be null");
        this.batchSize = batchSize > 0 ? batchSize : 50;
        this.pollInterval = Objects.requireNonNull(pollInterval, "pollInterval must not be null");
        this.retryBackoff = Objects.requireNonNull(retryBackoff, "retryBackoff must not be null");
        this.maxRetries = maxRetries > 0 ? maxRetries : 5;
        this.processedRetention = Objects.requireNonNull(processedRetention, "processedRetention must not be null");
        if (processedRetention.isNegative()) {
            throw new IllegalArgumentException("processedRetention must not be negative: " + processedRetention);
        }
        this.purgeInterval = Objects.requireNonNull(purgeInterval, "purgeInterval must not be null");
        if (purgeInterval.isNegative() || purgeInterval.isZero()) {
            throw new IllegalArgumentException("purgeInterval must be positive: " + purgeInterval);
        }
    }

    public TransactionalOutboxDispatcher(
            OutboxPort outboxPort,
            SchedulerPort schedulerPort,
            String workerId,
            Duration leaseDuration,
            int batchSize,
            Duration pollInterval,
            Duration retryBackoff,
            int maxRetries) {
        this(
                outboxPort,
                schedulerPort,
                workerId,
                leaseDuration,
                batchSize,
                pollInterval,
                retryBackoff,
                maxRetries,
                DEFAULT_PROCESSED_RETENTION,
                DEFAULT_PURGE_INTERVAL);
    }

    public TransactionalOutboxDispatcher(OutboxPort outboxPort, SchedulerPort schedulerPort, String workerId) {
        this(
                outboxPort,
                schedulerPort,
                workerId,
                Duration.ofSeconds(30),
                50,
                Duration.ofSeconds(2),
                Duration.ofSeconds(5),
                5,
                DEFAULT_PROCESSED_RETENTION,
                DEFAULT_PURGE_INTERVAL);
    }

    public int purgeDelivered() {
        try {
            Instant cutoff = Instant.now().minus(processedRetention);
            int purged = outboxPort.purgeProcessedBefore(cutoff);
            if (purged > 0) {
                LOGGER.fine(() -> "Purged " + purged + " delivered outbox events.");
            }
            ConsumerInboxPort inbox = consumerInbox.get();
            if (inbox != null) {
                int marks = inbox.purgeProcessedBefore(cutoff);
                if (marks > 0) {
                    LOGGER.fine(() -> "Purged " + marks + " consumer inbox marks.");
                }
            }
            return purged;
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, e, () -> "Purging delivered outbox events failed. The dispatcher carries on.");
            return 0;
        }
    }

    public void sweepInboxToo(ConsumerInboxPort inboxPort) {
        consumerInbox.set(Objects.requireNonNull(inboxPort, "inboxPort must not be null"));
    }

    public void registerConsumer(OutboxEventConsumer consumer) {
        consumers.add(Objects.requireNonNull(consumer, "consumer must not be null"));
    }

    public synchronized void start() {
        if (running.compareAndSet(false, true)) {
            AutoCloseable task = schedulerPort.repeatAsync(this::dispatchBatch, pollInterval, pollInterval);
            pollingTask.set(task);
            purgeTask.set(schedulerPort.repeatAsync(this::purgeDelivered, purgeInterval, purgeInterval));
            LOGGER.info(() -> "TransactionalOutboxDispatcher started with workerId=" + workerId);
        }
    }

    public int dispatchBatch() {
        if (!running.get() || consumers.isEmpty()) {
            return 0;
        }

        try {
            OutboxClaim claim = outboxPort.claimPendingBatch(workerId, leaseDuration, batchSize);
            List<OutboxEventRecord> events = claim.claimedEvents();
            if (events.isEmpty() || consumers.isEmpty()) {
                return 0;
            }

            int processedCount = 0;
            for (OutboxEventRecord event : events) {
                boolean success = true;
                String failureMessage = null;

                for (OutboxEventConsumer consumer : consumers) {
                    try {
                        consumer.consume(event);
                    } catch (Exception e) {
                        success = false;
                        failureMessage = e.getMessage() != null
                                ? e.getMessage()
                                : e.getClass().getSimpleName();
                        LOGGER.log(
                                Level.WARNING, "Error dispatching outbox event " + event.eventId() + " to consumer", e);
                        break;
                    }
                }

                if (success) {
                    boolean completed = outboxPort.completeClaim(event.eventId(), workerId, claim.claimToken());
                    if (completed) {
                        processedCount++;
                    } else {
                        LOGGER.warning(() -> "STALE_OUTBOX_WORKER_FENCED: " + workerId + " lost its claim on event "
                                + event.eventId() + " and left it to its new owner");
                    }
                } else {
                    String message = failureMessage != null ? failureMessage : "Unknown failure during event dispatch";
                    outboxPort.recordFailure(
                            event.eventId(), workerId, claim.claimToken(), message, retryBackoff, maxRetries);
                }
            }
            return processedCount;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Unexpected error in TransactionalOutboxDispatcher dispatch loop", e);
            return 0;
        }
    }

    public boolean isRunning() {
        return running.get();
    }

    @Override
    @SuppressWarnings("EmptyCatch")
    public synchronized void close() {
        running.set(false);
        for (AtomicReference<AutoCloseable> holder : List.of(pollingTask, purgeTask)) {
            AutoCloseable task = holder.getAndSet(null);
            if (task != null) {
                try {
                    task.close();
                } catch (Exception ignored) {
                    // ignored
                }
            }
        }
        LOGGER.info("TransactionalOutboxDispatcher stopped.");
    }

    public void stop() {
        close();
    }
}
