package com.uxplima.uxmskyblock.core.domain.stranger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class DistressPalette {

    public record Rule(String from, String to) {

        public Rule {
            Objects.requireNonNull(from, "from must not be null");
            Objects.requireNonNull(to, "to must not be null");
            if (to.isBlank()) {
                throw new IllegalArgumentException("a rule is FROM:TO");
            }
            from = new NamePattern(from).written();
        }

        public static Optional<Rule> parse(String written) {
            String[] parts = written.trim().toUpperCase(Locale.ROOT).split(":", -1);
            if (parts.length != 2) {
                return Optional.empty();
            }
            try {
                return Optional.of(new Rule(parts[0].trim(), parts[1].trim()));
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }

        boolean matches(String block) {
            return new NamePattern(from).matches(block);
        }
    }

    private final List<Rule> rules;
    private final Map<String, String> answered = new ConcurrentHashMap<>();

    public DistressPalette(List<Rule> rules) {
        this.rules = List.copyOf(rules);
    }

    public static DistressPalette parse(List<String> written, List<String> unread) {
        List<Rule> rules = new ArrayList<>();
        for (String line : written) {
            Optional<Rule> rule = Rule.parse(line);
            if (rule.isPresent()) {
                rules.add(rule.get());
            } else {
                unread.add(line);
            }
        }
        return new DistressPalette(rules);
    }

    public List<Rule> rules() {
        return rules;
    }

    public String distressed(String block) {
        return answered.computeIfAbsent(block, this::firstMatch);
    }

    private String firstMatch(String block) {
        for (Rule rule : rules) {
            if (rule.matches(block)) {
                return rule.to();
            }
        }
        return block;
    }
}
