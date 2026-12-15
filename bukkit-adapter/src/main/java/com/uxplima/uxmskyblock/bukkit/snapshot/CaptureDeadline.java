package com.uxplima.uxmskyblock.bukkit.snapshot;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

final class CaptureDeadline {

    private CaptureDeadline() {}

    static Duration checked(Duration timeout) {
        Objects.requireNonNull(timeout, "timeout must not be null");
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("A capture timeout must be positive: " + timeout);
        }
        return timeout;
    }

    static void await(List<CompletableFuture<Void>> regions, Duration timeout) {
        try {
            CompletableFuture.allOf(regions.toArray(CompletableFuture<?>[]::new))
                    .get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException late) {
            throw new IllegalStateException(
                    "A region did not hand its chunks over within " + timeout + ", so nothing was captured", late);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The capture was interrupted, so nothing was captured", interrupted);
        } catch (ExecutionException failed) {
            throw new IllegalStateException("A region failed its part of the capture", failed.getCause());
        }
    }
}
