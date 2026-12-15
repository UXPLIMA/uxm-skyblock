package com.uxplima.uxmskyblock.core.application.event;

import java.time.Duration;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.domain.event.EventId;
import com.uxplima.uxmskyblock.core.domain.event.OutboxClaim;
import com.uxplima.uxmskyblock.core.domain.event.OutboxEventRecord;

public interface OutboxPort {

    void stageEvent(EventId eventId, String eventType, String aggregateId, String payload);

    OutboxClaim claimPendingBatch(String workerId, Duration leaseDuration, int batchSize);

    boolean completeClaim(EventId eventId, String workerId, String claimToken);

    void recordFailure(
            EventId eventId,
            String workerId,
            String claimToken,
            String errorMessage,
            Duration retryBackoff,
            int maxRetries);

    Optional<OutboxEventRecord> findById(EventId eventId);

    int getPendingCount();

    int purgeProcessedBefore(java.time.Instant before);
}
