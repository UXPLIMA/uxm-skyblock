package com.uxplima.uxmskyblock.core.domain.oneblock;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

public record OneBlockPhases(List<OneBlockPhase> phases, AfterTheLast afterTheLast, Map<String, List<String>> next) {

    public enum AfterTheLast {
        STAY,
        REPEAT
    }

    public OneBlockPhases {
        Objects.requireNonNull(phases, "phases");
        Objects.requireNonNull(afterTheLast, "afterTheLast");
        if (phases.isEmpty()) {
            throw new IllegalArgumentException("OneBlock needs at least one phase");
        }
        Set<String> seen = new HashSet<>();
        for (OneBlockPhase phase : phases) {
            if (!seen.add(phase.key())) {
                throw new IllegalArgumentException("Two phases are both called " + phase.key());
            }
        }
        phases = List.copyOf(phases);
        Objects.requireNonNull(next, "next");
        Map<String, List<String>> copied = new java.util.LinkedHashMap<>();
        next.forEach((phase, options) -> {
            if (!seen.contains(phase)) {
                throw new IllegalArgumentException("No phase is called " + phase + ", so it cannot branch");
            }
            for (String option : options) {
                if (!seen.contains(option)) {
                    throw new IllegalArgumentException(phase + " is followed by " + option + ", which is no phase");
                }
            }
            copied.put(phase, List.copyOf(options));
        });
        next = java.util.Collections.unmodifiableMap(copied);
    }

    public OneBlockPhases(List<OneBlockPhase> phases, AfterTheLast afterTheLast) {
        this(phases, afterTheLast, Map.of());
    }

    public List<String> optionsAfter(String phase) {
        List<String> options = next.getOrDefault(phase, List.of());
        return options.size() > 1 ? options : List.of();
    }

    public OneBlockPhases route(Map<String, String> picks) {
        Objects.requireNonNull(picks, "picks");
        if (next.isEmpty()) {
            return this;
        }
        Map<String, Integer> index = new java.util.HashMap<>();
        for (int at = 0; at < phases.size(); at++) {
            index.put(phases.get(at).key(), at);
        }
        List<OneBlockPhase> way = new java.util.ArrayList<>();
        Set<String> gone = new HashSet<>();
        @org.jspecify.annotations.Nullable OneBlockPhase at = phases.getFirst();
        while (at != null && gone.add(at.key())) {
            way.add(at);
            List<String> options = next.get(at.key());
            String following;
            if (options == null) {
                int after = index.getOrDefault(at.key(), phases.size()) + 1;
                following = after < phases.size() ? phases.get(after).key() : null;
            } else if (options.isEmpty()) {
                following = null;
            } else {
                String picked = picks.get(at.key());
                following = picked != null && options.contains(picked) ? picked : options.getFirst();
            }
            Integer found = following == null ? null : index.get(following);
            at = found == null ? null : phases.get(found);
        }
        return new OneBlockPhases(way, afterTheLast);
    }

    public long cycleLength() {
        long total = 0;
        for (OneBlockPhase phase : phases) {
            total = Math.addExact(total, phase.blocks());
        }
        return total;
    }

    public java.util.OptionalLong startOf(String key) {
        Objects.requireNonNull(key, "key");
        long before = 0;
        for (OneBlockPhase phase : phases) {
            if (phase.key().equals(key)) {
                return java.util.OptionalLong.of(before);
            }
            before = Math.addExact(before, phase.blocks());
        }
        return java.util.OptionalLong.empty();
    }

    public long cycleOf(long broken) {
        if (broken < 0) {
            throw new IllegalArgumentException("A count of breaks cannot be negative: " + broken);
        }
        return afterTheLast == AfterTheLast.REPEAT ? broken / cycleLength() : 0;
    }

    public Position positionAt(long broken) {
        if (broken < 0) {
            throw new IllegalArgumentException("A count of breaks cannot be negative: " + broken);
        }
        long cycle = cycleLength();
        long within = broken;
        if (broken >= cycle) {
            if (afterTheLast == AfterTheLast.STAY) {
                OneBlockPhase last = phases.getLast();
                return new Position(phases.size() - 1, last, last.blocks() + (broken - cycle), last.blocks());
            }
            within = broken % cycle;
        }
        for (int index = 0; index < phases.size(); index++) {
            OneBlockPhase phase = phases.get(index);
            if (within < phase.blocks()) {
                return new Position(index, phase, within, phase.blocks());
            }
            within -= phase.blocks();
        }
        throw new IllegalStateException("A count inside the cycle fell outside every phase: " + broken);
    }

    public String nextBlock(long broken, RandomGenerator random) {
        return positionAt(broken).phase().blockPool().draw(random).orElseThrow();
    }

    public Optional<String> nextCreature(long broken, RandomGenerator random) {
        OneBlockPhase phase = positionAt(broken).phase();
        if (phase.creaturePool().isEmpty() || random.nextDouble() >= phase.creatureChance()) {
            return Optional.empty();
        }
        return phase.creaturePool().draw(random);
    }

    public boolean startsAPhase(long broken) {
        return broken > 0 && positionAt(broken).intoPhase() == 0;
    }

    public record Position(int index, OneBlockPhase phase, long intoPhase, long phaseLength) {}
}
