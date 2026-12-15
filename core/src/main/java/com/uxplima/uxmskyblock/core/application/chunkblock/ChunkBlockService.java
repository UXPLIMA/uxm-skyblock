package com.uxplima.uxmskyblock.core.application.chunkblock;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkPos;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkTerritory;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkUnlockRules;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;

public final class ChunkBlockService {

    public enum Outcome {
        UNLOCKED,
        ALREADY_OPEN,
        NOT_BESIDE_TERRITORY,
        OUTSIDE_ISLAND,
        LEVEL_TOO_LOW,
        NOT_CHUNKBLOCK,
        TAKEN
    }

    public record UnlockResult(Outcome outcome, long nextRequirement) {}

    private final ChunkTerritoryPort port;
    private final ChunkUnlockRules rules;
    private final Map<IslandId, ChunkTerritory> memory = new ConcurrentHashMap<>();
    private final Map<IslandId, Object> locks = new ConcurrentHashMap<>();
    private final List<BiConsumer<IslandId, List<ChunkPos>>> closedListeners = new CopyOnWriteArrayList<>();
    private final List<BiConsumer<IslandId, ChunkPos>> openedListeners = new CopyOnWriteArrayList<>();

    public ChunkBlockService(ChunkTerritoryPort port, ChunkUnlockRules rules) {
        this(port, rules, false);
    }

    public ChunkBlockService(ChunkTerritoryPort port, ChunkUnlockRules rules, boolean keepHeld) {
        this.port = Objects.requireNonNull(port, "port must not be null");
        this.rules = Objects.requireNonNull(rules, "rules must not be null");
        this.keepHeld = keepHeld;
    }

    private final boolean keepHeld;

    public ChunkUnlockRules rules() {
        return rules;
    }

    public int prime() {
        Map<IslandId, ChunkTerritory> all = port.findAll();
        all.forEach(memory::putIfAbsent);
        return all.size();
    }

    public void start(IslandId islandId, int blockX, int blockZ) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        ChunkPos origin = ChunkPos.ofBlock(blockX, blockZ);
        port.start(islandId, origin);
        memory.put(islandId, port.find(islandId).orElseGet(() -> ChunkTerritory.startingAt(origin)));
    }

    public Optional<Boolean> isOpen(IslandId islandId, ChunkPos chunk) {
        ChunkTerritory territory = memory.get(islandId);
        return territory == null ? Optional.empty() : Optional.of(territory.isOpen(chunk));
    }

    public Optional<ChunkTerritory> inMemory(IslandId islandId) {
        ChunkTerritory territory = memory.get(islandId);
        return territory == null ? Optional.empty() : Optional.of(copyOf(territory));
    }

    public Optional<ChunkTerritory> territory(IslandId islandId) {
        ChunkTerritory held = memory.get(islandId);
        if (held != null) {
            return Optional.of(copyOf(held));
        }
        Optional<ChunkTerritory> read = port.find(islandId);
        read.ifPresent(found -> memory.putIfAbsent(islandId, found));
        return read.map(ChunkBlockService::copyOf);
    }

    public UnlockResult unlock(IslandId islandId, ChunkPos chunk, IslandBounds bounds, long level) {
        Objects.requireNonNull(bounds, "bounds must not be null");
        return openWith(islandId, chunk, territory -> territory.unlock(chunk, bounds, rules, level), false);
    }

    public UnlockResult open(IslandId islandId, ChunkPos chunk, IslandBounds bounds, boolean held) {
        Objects.requireNonNull(bounds, "bounds must not be null");
        return openWith(islandId, chunk, territory -> territory.open(chunk, bounds, held), !held);
    }

    private UnlockResult openWith(
            IslandId islandId,
            ChunkPos chunk,
            java.util.function.Function<ChunkTerritory, ChunkTerritory.Unlock> step,
            boolean bought) {
        Objects.requireNonNull(chunk, "chunk must not be null");
        UnlockResult opened;
        synchronized (lockOf(islandId)) {
            Optional<ChunkTerritory> current = territory(islandId);
            if (current.isEmpty()) {
                return new UnlockResult(Outcome.NOT_CHUNKBLOCK, 0);
            }
            ChunkTerritory next = current.get();
            ChunkTerritory.Unlock unlock = step.apply(next);
            if (unlock != ChunkTerritory.Unlock.UNLOCKED) {
                return new UnlockResult(Outcome.valueOf(unlock.name()), next.nextRequirement(rules));
            }
            if (!port.open(islandId, chunk, next.opened().size(), bought)) {
                port.find(islandId).ifPresent(read -> memory.put(islandId, read));
                return new UnlockResult(Outcome.TAKEN, nextRequirementOf(islandId));
            }
            memory.put(islandId, next);
            opened = new UnlockResult(Outcome.UNLOCKED, next.nextRequirement(rules));
        }
        for (BiConsumer<IslandId, ChunkPos> listener : openedListeners) {
            listener.accept(islandId, chunk);
        }
        return opened;
    }

    public List<ChunkPos> onLevel(IslandId islandId, long level) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        if (keepHeld) {
            return List.of();
        }
        List<ChunkPos> closed;
        synchronized (lockOf(islandId)) {
            ChunkTerritory held = memory.get(islandId);
            if (held == null) {
                return List.of();
            }
            ChunkTerritory next = copyOf(held);
            closed = next.relockFor(level, rules);
            if (closed.isEmpty()) {
                return List.of();
            }
            port.close(islandId, closed);
            memory.put(islandId, next);
        }
        tellClosed(islandId, closed);
        return closed;
    }

    public Optional<ChunkTerritory.Close> close(IslandId islandId, ChunkPos chunk) {
        Objects.requireNonNull(chunk, "chunk must not be null");
        ChunkTerritory.Close outcome;
        synchronized (lockOf(islandId)) {
            Optional<ChunkTerritory> current = territory(islandId);
            if (current.isEmpty()) {
                return Optional.empty();
            }
            ChunkTerritory next = current.get();
            outcome = next.close(chunk);
            if (outcome != ChunkTerritory.Close.CLOSED) {
                return Optional.of(outcome);
            }
            port.close(islandId, List.of(chunk));
            memory.put(islandId, next);
        }
        tellClosed(islandId, List.of(chunk));
        return Optional.of(outcome);
    }

    public Optional<List<ChunkPos>> reset(IslandId islandId) {
        List<ChunkPos> closed;
        synchronized (lockOf(islandId)) {
            Optional<ChunkTerritory> current = territory(islandId);
            if (current.isEmpty()) {
                return Optional.empty();
            }
            ChunkTerritory next = current.get();
            closed = next.closeAll();
            if (!closed.isEmpty()) {
                port.close(islandId, closed);
                memory.put(islandId, next);
            }
        }
        if (!closed.isEmpty()) {
            tellClosed(islandId, closed);
        }
        return Optional.of(closed);
    }

    private void tellClosed(IslandId islandId, List<ChunkPos> closed) {
        for (BiConsumer<IslandId, List<ChunkPos>> listener : closedListeners) {
            listener.accept(islandId, closed);
        }
    }

    public void whenOpened(BiConsumer<IslandId, ChunkPos> listener) {
        openedListeners.add(Objects.requireNonNull(listener, "listener must not be null"));
    }

    public void whenClosed(BiConsumer<IslandId, List<ChunkPos>> listener) {
        closedListeners.add(Objects.requireNonNull(listener, "listener must not be null"));
    }

    public void forget(IslandId islandId) {
        synchronized (lockOf(islandId)) {
            Optional<ChunkTerritory> stored = port.find(islandId);
            if (stored.isPresent()) {
                memory.put(islandId, stored.get());
                return;
            }
            memory.remove(islandId);
        }
        locks.remove(islandId);
    }

    private long nextRequirementOf(IslandId islandId) {
        ChunkTerritory held = memory.get(islandId);
        return held == null ? rules.requiredFor(1) : held.nextRequirement(rules);
    }

    Object lockOf(IslandId islandId) {
        return locks.computeIfAbsent(Objects.requireNonNull(islandId, "islandId must not be null"), id -> new Object());
    }

    private static ChunkTerritory copyOf(ChunkTerritory territory) {
        return new ChunkTerritory(territory.origin(), territory.opened(), territory.bought());
    }
}
