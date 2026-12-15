package com.uxplima.uxmskyblock.core.domain.chunkblock;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;

public final class ChunkTerritory {

    public enum Unlock {
        UNLOCKED,
        ALREADY_OPEN,
        NOT_BESIDE_TERRITORY,
        OUTSIDE_ISLAND,
        LEVEL_TOO_LOW
    }

    public enum Close {
        CLOSED,
        NOT_OPEN,
        CUTS_OFF
    }

    private final ChunkPos origin;
    private final List<ChunkPos> opened;
    private final Set<ChunkPos> bought;

    public ChunkTerritory(ChunkPos origin, List<ChunkPos> opened) {
        this(origin, opened, Set.of());
    }

    public ChunkTerritory(ChunkPos origin, List<ChunkPos> opened, Set<ChunkPos> bought) {
        this.origin = Objects.requireNonNull(origin, "origin must not be null");
        Objects.requireNonNull(opened, "opened must not be null");
        this.opened = new ArrayList<>(opened.size());
        Set<ChunkPos> seen = new LinkedHashSet<>();
        seen.add(origin);
        for (ChunkPos chunk : opened) {
            if (!seen.add(chunk)) {
                throw new IllegalArgumentException("the chunk " + chunk + " is opened twice");
            }
            this.opened.add(chunk);
        }
        this.bought = new LinkedHashSet<>(Objects.requireNonNull(bought, "bought must not be null"));
        if (!this.opened.containsAll(this.bought)) {
            throw new IllegalArgumentException("a bought chunk is an opened one");
        }
    }

    public static ChunkTerritory startingAt(ChunkPos origin) {
        return new ChunkTerritory(origin, List.of());
    }

    public ChunkPos origin() {
        return origin;
    }

    public List<ChunkPos> opened() {
        return List.copyOf(opened);
    }

    public Set<ChunkPos> open() {
        Set<ChunkPos> open = new LinkedHashSet<>();
        open.add(origin);
        open.addAll(opened);
        return java.util.Collections.unmodifiableSet(open);
    }

    public int size() {
        return opened.size() + 1;
    }

    public boolean isOpen(ChunkPos chunk) {
        return origin.equals(chunk) || opened.contains(chunk);
    }

    public Set<ChunkPos> bought() {
        return java.util.Collections.unmodifiableSet(bought);
    }

    public boolean isBought(ChunkPos chunk) {
        return bought.contains(chunk);
    }

    public int heldCount() {
        return opened.size() - bought.size();
    }

    public long nextRequirement(ChunkUnlockRules rules) {
        return rules.requiredFor(heldCount() + 1);
    }

    public Unlock placeFor(ChunkPos chunk, IslandBounds bounds) {
        if (isOpen(chunk)) {
            return Unlock.ALREADY_OPEN;
        }
        if (!chunk.overlaps(bounds)) {
            return Unlock.OUTSIDE_ISLAND;
        }
        if (!origin.touches(chunk) && opened.stream().noneMatch(chunk::touches)) {
            return Unlock.NOT_BESIDE_TERRITORY;
        }
        return Unlock.UNLOCKED;
    }

    public Unlock unlock(ChunkPos chunk, IslandBounds bounds, ChunkUnlockRules rules, long level) {
        Objects.requireNonNull(chunk, "chunk must not be null");
        Unlock place = placeFor(chunk, bounds);
        if (place != Unlock.UNLOCKED) {
            return place;
        }
        if (level < nextRequirement(rules)) {
            return Unlock.LEVEL_TOO_LOW;
        }
        opened.add(chunk);
        return Unlock.UNLOCKED;
    }

    public Unlock open(ChunkPos chunk, IslandBounds bounds, boolean held) {
        Objects.requireNonNull(chunk, "chunk must not be null");
        Unlock place = placeFor(chunk, bounds);
        if (place != Unlock.UNLOCKED) {
            return place;
        }
        opened.add(chunk);
        if (!held) {
            bought.add(chunk);
        }
        return Unlock.UNLOCKED;
    }

    public List<ChunkPos> relockFor(long level, ChunkUnlockRules rules) {
        List<ChunkPos> closed = new ArrayList<>();
        while (heldCount() > 0 && rules.requiredFor(heldCount()) > level) {
            Optional<ChunkPos> next = newestClosable();
            if (next.isEmpty()) {
                break;
            }
            opened.remove(next.get());
            closed.add(next.get());
        }
        return List.copyOf(closed);
    }

    public Close close(ChunkPos chunk) {
        Objects.requireNonNull(chunk, "chunk must not be null");
        if (!opened.contains(chunk)) {
            return Close.NOT_OPEN;
        }
        if (!joinedWithout(chunk)) {
            return Close.CUTS_OFF;
        }
        opened.remove(chunk);
        bought.remove(chunk);
        return Close.CLOSED;
    }

    public List<ChunkPos> closeAll() {
        List<ChunkPos> closed = new ArrayList<>(opened.reversed());
        opened.clear();
        bought.clear();
        return List.copyOf(closed);
    }

    private Optional<ChunkPos> newestClosable() {
        for (int i = opened.size() - 1; i >= 0; i--) {
            ChunkPos candidate = opened.get(i);
            if (!bought.contains(candidate) && joinedWithout(candidate)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    private boolean joinedWithout(ChunkPos left) {
        Set<ChunkPos> open = new LinkedHashSet<>(open());
        open.remove(left);
        Set<ChunkPos> reached = new LinkedHashSet<>();
        java.util.ArrayDeque<ChunkPos> queue = new java.util.ArrayDeque<>();
        queue.add(origin);
        reached.add(origin);
        while (!queue.isEmpty()) {
            for (ChunkPos next : queue.poll().neighbours()) {
                if (open.contains(next) && reached.add(next)) {
                    queue.add(next);
                }
            }
        }
        return reached.size() == open.size();
    }

    public ChunkPos nearestOpenTo(ChunkPos chunk) {
        ChunkPos best = origin;
        long bestDistance = distance(origin, chunk);
        for (ChunkPos candidate : opened) {
            long d = distance(candidate, chunk);
            if (d < bestDistance) {
                best = candidate;
                bestDistance = d;
            }
        }
        return best;
    }

    private static long distance(ChunkPos a, ChunkPos b) {
        long dx = (long) a.x() - b.x();
        long dz = (long) a.z() - b.z();
        return dx * dx + dz * dz;
    }
}
