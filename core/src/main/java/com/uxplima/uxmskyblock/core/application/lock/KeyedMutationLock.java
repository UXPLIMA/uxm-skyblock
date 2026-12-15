package com.uxplima.uxmskyblock.core.application.lock;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

public final class KeyedMutationLock<K> {

    private record Guard(ReentrantLock lock, int users) {}

    private final Map<K, Guard> locks = new ConcurrentHashMap<>();

    public <T> T inside(K key, Supplier<T> work) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(work, "work must not be null");

        ReentrantLock lock = acquire(key);
        lock.lock();
        try {
            return work.get();
        } finally {
            lock.unlock();
            release(key);
        }
    }

    public void inside(K key, Runnable work) {
        Objects.requireNonNull(work, "work must not be null");
        var unused = inside(key, () -> {
            work.run();
            return Boolean.TRUE;
        });
    }

    public boolean isHeld(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Guard guard = locks.get(key);
        return guard != null && guard.lock().isLocked();
    }

    public int held() {
        return locks.size();
    }

    private ReentrantLock acquire(K key) {
        return Objects.requireNonNull(locks.compute(
                        key,
                        (ignored, existing) -> existing == null
                                ? new Guard(new ReentrantLock(), 1)
                                : new Guard(existing.lock(), existing.users() + 1)))
                .lock();
    }

    private void release(K key) {
        var unused = locks.computeIfPresent(
                key,
                (ignored, existing) -> existing.users() <= 1 ? null : new Guard(existing.lock(), existing.users() - 1));
    }
}
