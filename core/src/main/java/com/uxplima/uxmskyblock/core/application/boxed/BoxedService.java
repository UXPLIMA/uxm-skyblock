package com.uxplima.uxmskyblock.core.application.boxed;

import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.concurrent.ConcurrentHashMap;

import com.uxplima.uxmskyblock.core.domain.boxed.AdvancementFacts;
import com.uxplima.uxmskyblock.core.domain.boxed.BoxOffset;
import com.uxplima.uxmskyblock.core.domain.boxed.BoxRules;
import com.uxplima.uxmskyblock.core.domain.boxed.BoxSide;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public final class BoxedService {

    public record Grown(IslandId islandId, int blocks, int fromRadius, int toRadius) {}

    private final BoxedIslandsPort port;
    private final BoxRules rules;
    private final Map<IslandId, Long> earned = new ConcurrentHashMap<>();
    private final BoxOffsetsPort offsetsPort;
    private final Map<IslandId, BoxOffset> offsets = new ConcurrentHashMap<>();
    private final BoxSidesPort sidesPort;
    private final Map<IslandId, BoxSide> sides = new ConcurrentHashMap<>();

    public BoxedService(BoxedIslandsPort port, BoxRules rules) {
        this(port, rules, new KeptInMemory(), new SidesInMemory());
    }

    public BoxedService(BoxedIslandsPort port, BoxRules rules, BoxOffsetsPort offsetsPort, BoxSidesPort sidesPort) {
        this.port = Objects.requireNonNull(port, "port must not be null");
        this.rules = Objects.requireNonNull(rules, "rules must not be null");
        this.offsetsPort = Objects.requireNonNull(offsetsPort, "offsetsPort must not be null");
        this.sidesPort = Objects.requireNonNull(sidesPort, "sidesPort must not be null");
    }

    private static final class SidesInMemory implements BoxSidesPort {
        private final Map<IslandId, BoxSide> kept = new ConcurrentHashMap<>();

        @Override
        public Map<IslandId, BoxSide> findAll() {
            return Map.copyOf(kept);
        }

        @Override
        public void choose(IslandId islandId, BoxSide side) {
            kept.put(islandId, side);
        }
    }

    private static final class KeptInMemory implements BoxOffsetsPort {
        private final Map<IslandId, BoxOffset> kept = new ConcurrentHashMap<>();

        @Override
        public Map<IslandId, BoxOffset> findAll() {
            return Map.copyOf(kept);
        }

        @Override
        public void move(IslandId islandId, BoxOffset offset) {
            kept.put(islandId, offset);
        }
    }

    public BoxRules rules() {
        return rules;
    }

    public int prime() {
        Map<IslandId, Long> all = port.findAll();
        all.forEach(earned::putIfAbsent);
        offsetsPort.findAll().forEach(offsets::putIfAbsent);
        sidesPort.findAll().forEach(sides::putIfAbsent);
        return all.size();
    }

    public void start(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        port.add(islandId);
        earned.putIfAbsent(islandId, 0L);
    }

    public boolean isBoxed(IslandId islandId) {
        return earned.containsKey(islandId);
    }

    public OptionalInt radius(IslandId islandId) {
        Long blocks = earned.get(islandId);
        if (blocks == null) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(boxed(islandId, blocks));
    }

    private int boxed(IslandId islandId, long blocks) {
        return Math.min(
                rules.radius(blocks), rules.maxRadius() - offset(islandId).reach());
    }

    public BoxOffset offset(IslandId islandId) {
        return offsets.getOrDefault(islandId, BoxOffset.NONE);
    }

    public OptionalInt reach(IslandId islandId) {
        OptionalInt radius = radius(islandId);
        return radius.isEmpty()
                ? radius
                : OptionalInt.of(radius.getAsInt() + offset(islandId).reach());
    }

    public boolean canMove(IslandId islandId, BoxOffset to) {
        Long blocks = earned.get(islandId);
        return blocks != null && rules.radius(blocks) + to.reach() <= rules.maxRadius();
    }

    public com.uxplima.uxmskyblock.core.domain.result.Result<BoxOffset, String> move(IslandId islandId, BoxOffset to) {
        Objects.requireNonNull(to, "to must not be null");
        if (!isBoxed(islandId)) {
            return com.uxplima.uxmskyblock.core.domain.result.Result.err("boxed.move.no_box");
        }
        if (!canMove(islandId, to)) {
            return com.uxplima.uxmskyblock.core.domain.result.Result.err("boxed.move.too_far");
        }
        offsetsPort.move(islandId, to);
        offsets.put(islandId, to);
        return com.uxplima.uxmskyblock.core.domain.result.Result.ok(to);
    }

    public java.util.Optional<Grown> earn(IslandId islandId, AdvancementFacts advancement) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(advancement, "advancement must not be null");
        int blocks = rules.blocksFor(advancement);
        if (blocks <= 0 || !isBoxed(islandId) || !port.earn(islandId, advancement.key(), blocks)) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(grewBy(islandId, blocks));
    }

    private Grown grewBy(IslandId islandId, int blocks) {
        long before = earned.merge(islandId, (long) blocks, Long::sum) - blocks;
        int from = boxed(islandId, before);
        lean(islandId, before, before + blocks);
        return new Grown(islandId, blocks, from, boxed(islandId, before + blocks));
    }

    private void lean(IslandId islandId, long before, long after) {
        BoxSide side = side(islandId);
        if (side == BoxSide.ALL) {
            return;
        }
        BoxOffset now = offset(islandId);
        for (int step = rules.radius(after) - rules.radius(before); step > 0; step--) {
            BoxOffset next = new BoxOffset(now.dx() + side.stepX() * step, now.dz() + side.stepZ() * step);
            if (canMove(islandId, next)) {
                offsetsPort.move(islandId, next);
                offsets.put(islandId, next);
                return;
            }
        }
    }

    public BoxSide side(IslandId islandId) {
        return sides.getOrDefault(islandId, BoxSide.ALL);
    }

    public boolean choose(IslandId islandId, BoxSide side) {
        Objects.requireNonNull(side, "side must not be null");
        if (!isBoxed(islandId)) {
            return false;
        }
        sidesPort.choose(islandId, side);
        sides.put(islandId, side);
        return true;
    }

    public long bought(IslandId islandId) {
        return port.bought(islandId);
    }

    public java.util.Optional<Grown> buy(IslandId islandId, int blocks) {
        if (blocks < 1) {
            throw new IllegalArgumentException("a purchase grows the box at least one block: " + blocks);
        }
        if (!isBoxed(islandId)) {
            return java.util.Optional.empty();
        }
        for (long next = port.bought(islandId) + 1, tries = 0; tries < 64; next++, tries++) {
            if (port.earn(islandId, BoxedIslandsPort.BOUGHT + next, blocks)) {
                return java.util.Optional.of(grewBy(islandId, blocks));
            }
        }
        throw new IllegalStateException("The growth island " + islandId + " bought could not be written down.");
    }

    public java.util.Optional<Grown> grant(IslandId islandId, int blocks) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        if (!isBoxed(islandId)) {
            return java.util.Optional.empty();
        }
        port.grant(islandId, blocks);
        long before = earned.merge(islandId, (long) blocks, Long::sum) - blocks;
        return java.util.Optional.of(
                new Grown(islandId, blocks, boxed(islandId, before), boxed(islandId, before + blocks)));
    }

    public java.util.Optional<Grown> resize(IslandId islandId, int radius) {
        if (radius < rules.startRadius() || radius > rules.maxRadius()) {
            throw new IllegalArgumentException(
                    "a box reaches from " + rules.startRadius() + " to " + rules.maxRadius() + ", not " + radius);
        }
        Long now = earned.get(islandId);
        if (now == null) {
            return java.util.Optional.empty();
        }
        return grant(islandId, Math.toIntExact(radius - rules.startRadius() - now));
    }

    public void forget(IslandId islandId) {
        OptionalLong stored = port.find(islandId);
        if (stored.isPresent()) {
            earned.put(islandId, stored.getAsLong());
        } else {
            earned.remove(islandId);
            offsets.remove(islandId);
            sides.remove(islandId);
        }
    }
}
