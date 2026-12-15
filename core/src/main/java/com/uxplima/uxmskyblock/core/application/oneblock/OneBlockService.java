package com.uxplima.uxmskyblock.core.application.oneblock;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.random.RandomGenerator;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.oneblock.OneBlockPhase;
import com.uxplima.uxmskyblock.core.domain.oneblock.OneBlockPhases;
import org.jspecify.annotations.Nullable;

public final class OneBlockService {

    private final OneBlockWaiting waiting = new OneBlockWaiting(this);

    private final OneBlockBranching branching = new OneBlockBranching(this);

    final OneBlockMemory memory = new OneBlockMemory(this);

    private static final Logger LOGGER = Logger.getLogger(OneBlockService.class.getName());

    public record Broken(
            String nextBlock,
            Optional<String> creature,
            OneBlockPhases.Position position,
            boolean phaseBegan,
            Optional<OneBlockPhase> finished,
            long cycle,
            long nextCycle,
            java.util.List<Coming> coming) {

        public Broken {
            coming = java.util.List.copyOf(coming);
        }
    }

    public record Coming(String creature, long inBreaks) {}

    public record Changed(long was, long now) {}

    final OneBlockProgressPort progress;
    final OneBlockRewardPort rewards;
    final OneBlockWaitPort waits;
    final OneBlockBranchPort branches;

    private volatile int lookAhead;

    volatile OneBlockPhases phases;
    final RandomGenerator random;
    final Map<IslandId, CountedIsland> counted = new ConcurrentHashMap<>();

    volatile boolean primed;

    final java.util.Set<IslandId> forgotten = ConcurrentHashMap.newKeySet();

    final java.util.Set<IslandId> notOneBlock = ConcurrentHashMap.newKeySet();

    public OneBlockService(OneBlockProgressPort progress, OneBlockPhases phases, RandomGenerator random) {
        this(progress, OneBlockRewardPort.NONE, phases, random);
    }

    public OneBlockService(
            OneBlockProgressPort progress, OneBlockRewardPort rewards, OneBlockPhases phases, RandomGenerator random) {
        this(progress, rewards, OneBlockWaitPort.NONE, phases, random);
    }

    public OneBlockService(
            OneBlockProgressPort progress,
            OneBlockRewardPort rewards,
            OneBlockWaitPort waits,
            OneBlockPhases phases,
            RandomGenerator random) {
        this(progress, rewards, waits, OneBlockBranchPort.NONE, phases, random);
    }

    public OneBlockService(
            OneBlockProgressPort progress,
            OneBlockRewardPort rewards,
            OneBlockWaitPort waits,
            OneBlockBranchPort branches,
            OneBlockPhases phases,
            RandomGenerator random) {
        this.progress = Objects.requireNonNull(progress, "progress must not be null");
        this.branches = Objects.requireNonNull(branches, "branches must not be null");
        this.rewards = Objects.requireNonNull(rewards, "rewards must not be null");
        this.waits = Objects.requireNonNull(waits, "waits must not be null");
        this.phases = Objects.requireNonNull(phases, "phases must not be null");
        this.random = Objects.requireNonNull(random, "random must not be null");
    }

    public void usePhases(OneBlockPhases phases) {
        this.phases = Objects.requireNonNull(phases, "phases must not be null");
        for (CountedIsland held : counted.values()) {
            held.route = null;
            synchronized (held.ahead) {
                held.ahead.clear();
            }
        }
    }

    public Optional<OneBlockProgressPort.OneBlockIsland> island(IslandId islandId) {
        CountedIsland held = memory.held(islandId);
        if (held == null) {
            return Optional.empty();
        }
        OneBlockProgressPort.OneBlockIsland stored = held.stored;
        return Optional.of(new OneBlockProgressPort.OneBlockIsland(
                islandId, stored.x(), stored.y(), stored.z(), held.total.get()));
    }

    public Optional<OneBlockProgressPort.OneBlockIsland> inMemory(IslandId islandId) {
        CountedIsland held = counted.get(islandId);
        if (held == null) {
            return Optional.empty();
        }
        OneBlockProgressPort.OneBlockIsland stored = held.stored;
        return Optional.of(new OneBlockProgressPort.OneBlockIsland(
                islandId, stored.x(), stored.y(), stored.z(), held.total.get()));
    }

    public OneBlockPhases phases() {
        return phases;
    }

    public Optional<OneBlockPhases.Position> position(IslandId islandId) {
        CountedIsland held = memory.held(islandId);
        return held == null
                ? Optional.empty()
                : Optional.of(memory.routeOf(held).positionAt(held.total.get()));
    }

    public Optional<String> blockNow(IslandId islandId) {
        CountedIsland held = memory.held(islandId);
        return held == null
                ? Optional.empty()
                : Optional.of(memory.routeOf(held).nextBlock(held.total.get(), random));
    }

    public Optional<Broken> onBreak(IslandId islandId) {
        CountedIsland held = memory.held(islandId);
        if (held == null) {
            return Optional.empty();
        }
        long broken = held.total.incrementAndGet();
        held.unwritten.incrementAndGet();
        OneBlockPhases way = memory.routeOf(held);
        DrawnAhead now;
        java.util.List<Coming> coming = new java.util.ArrayList<>();
        synchronized (held.ahead) {
            while (!held.ahead.isEmpty() && held.ahead.peekFirst().at() < broken) {
                held.ahead.pollFirst();
            }
            DrawnAhead first = held.ahead.peekFirst();
            now = first != null && first.at() == broken ? held.ahead.pollFirst() : memory.draw(way, broken);
            DrawnAhead last = held.ahead.peekLast();
            for (long at = last == null ? broken + 1 : last.at() + 1; at <= broken + lookAhead; at++) {
                DrawnAhead next = memory.draw(way, at);
                held.ahead.addLast(next);
                long in = at - broken;
                next.creature().ifPresent(creature -> coming.add(new Coming(creature, in)));
            }
        }
        return Optional.of(new Broken(
                now.block(),
                now.creature(),
                way.positionAt(broken),
                way.startsAPhase(broken),
                way.startsAPhase(broken)
                        ? Optional.of(way.positionAt(broken - 1).phase())
                        : Optional.empty(),
                way.cycleOf(broken - 1),
                way.cycleOf(broken),
                coming));
    }

    public void lookAhead(int breaks) {
        if (breaks < 0) {
            throw new IllegalArgumentException("Nothing is drawn behind a break: " + breaks);
        }
        this.lookAhead = breaks;
    }

    static void drawAgain(CountedIsland held) {
        synchronized (held.ahead) {
            held.ahead.clear();
        }
    }

    public boolean claim(IslandId islandId, String phase, String reward, long cycle) {
        CountedIsland held = memory.held(islandId);
        if (held == null) {
            return false;
        }
        boolean[] owed = {false};
        held.paid.compute(paidKey(phase, reward), (key, last) -> {
            if (last != null && last >= cycle) {
                return last;
            }
            owed[0] = true;
            return cycle;
        });
        return owed[0];
    }

    public boolean record(IslandId islandId, String phase, String reward, long cycle) {
        try {
            return rewards.pay(islandId, phase, reward, cycle);
        } catch (RuntimeException failed) {
            LOGGER.log(
                    Level.WARNING,
                    failed,
                    () -> "Recording the OneBlock reward " + phase + "/" + reward + " of island " + islandId
                            + " failed, so it is not paid.");
            return false;
        }
    }

    public Optional<OneBlockPhases> phasesOf(IslandId islandId) {
        CountedIsland held = memory.held(islandId);
        return held == null ? Optional.empty() : Optional.of(memory.routeOf(held));
    }

    public Optional<OneBlockPhases> phasesInMemory(IslandId islandId) {
        CountedIsland held = counted.get(islandId);
        return held == null ? Optional.empty() : Optional.of(memory.routeOf(held));
    }

    public Optional<OneBlockWaitPort.Waiting> waiting(IslandId islandId) {
        CountedIsland held = memory.held(islandId);
        return held == null ? Optional.empty() : Optional.ofNullable(held.waiting.get());
    }

    private static String paidKey(String phase, String reward) {
        return phase + '\n' + reward;
    }

    static void remember(CountedIsland held, java.util.List<OneBlockRewardPort.Paid> paid) {
        for (OneBlockRewardPort.Paid one : paid) {
            held.paid.merge(paidKey(one.phase(), one.reward()), one.cycle(), Math::max);
        }
    }

    public Optional<Changed> setBroken(IslandId islandId, long count) {
        if (count < 0) {
            throw new IllegalArgumentException("A count of breaks cannot be negative: " + count);
        }
        CountedIsland held = memory.held(islandId);
        if (held == null) {
            return Optional.empty();
        }
        long was = held.total.getAndSet(count);
        drawAgain(held);
        held.replaced.set(true);
        memory.writeNow(islandId, held);
        return Optional.of(new Changed(was, count));
    }

    public Optional<Changed> addBroken(IslandId islandId, long breaks) {
        CountedIsland held = memory.held(islandId);
        if (held == null) {
            return Optional.empty();
        }
        long was;
        long now;
        do {
            was = held.total.get();
            now = Math.max(0, Math.addExact(was, breaks));
        } while (!held.total.compareAndSet(was, now));
        drawAgain(held);
        held.replaced.set(true);
        memory.writeNow(islandId, held);
        return Optional.of(new Changed(was, now));
    }

    public String start(IslandId islandId, int x, int y, int z) {
        progress.start(islandId, x, y, z);
        rewards.clear(islandId);
        waits.clear(islandId);
        branches.clear(islandId);
        notOneBlock.remove(islandId);
        counted.put(islandId, new CountedIsland(new OneBlockProgressPort.OneBlockIsland(islandId, x, y, z, 0)));
        return phases.route(Map.of()).nextBlock(0, random);
    }

    public int flush() {
        int written = 0;
        for (Map.Entry<IslandId, CountedIsland> entry : counted.entrySet()) {
            if (memory.writeNow(entry.getKey(), entry.getValue())) {
                written++;
            }
        }
        return written;
    }

    public void forgetIsland(IslandId islandId) {
        notOneBlock.remove(islandId);
        forgotten.add(islandId);
        CountedIsland held = counted.remove(islandId);
        if (held == null) {
            return;
        }
        memory.writeNow(islandId, held);
    }

    public int prime() {
        return memory.prime();
    }

    public java.util.List<String> branchAhead(IslandId islandId) {
        return branching.branchAhead(islandId);
    }

    public boolean pick(IslandId islandId, String phase, String chosen) {
        return branching.pick(islandId, phase, chosen);
    }

    public boolean storePick(IslandId islandId, String phase) {
        return branching.storePick(islandId, phase);
    }

    public Optional<OneBlockPhase> phaseAhead(IslandId islandId) {
        return branching.phaseAhead(islandId);
    }

    public boolean waitBefore(IslandId islandId, String phase, @Nullable Instant until) {
        return waiting.waitBefore(islandId, phase, until);
    }

    public boolean endWait(IslandId islandId, OneBlockWaitPort.Waiting ended) {
        return waiting.endWait(islandId, ended);
    }

    public boolean storeWait(IslandId islandId) {
        return waiting.storeWait(islandId);
    }

    public java.util.List<OneBlockWaitPort.Waiting> timedWaits() {
        return waiting.timedWaits();
    }
}
