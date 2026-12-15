package com.uxplima.uxmskyblock.bukkit.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import org.spongepowered.configurate.ConfigurationNode;

public record VisitorsConfiguration(List<String> blockedCommands, long mostFee) {

    public static final long SHIPPED_MOST_FEE = 1_000_000L;

    public VisitorsConfiguration(List<String> blockedCommands) {
        this(blockedCommands, SHIPPED_MOST_FEE);
    }

    public VisitorsConfiguration {
        mostFee = Math.max(0, mostFee);
        List<String> written = new ArrayList<>();
        for (String command : Objects.requireNonNull(blockedCommands, "blockedCommands must not be null")) {
            String line = words(command);
            if (!line.isEmpty()) {
                written.add(line);
            }
        }
        blockedCommands = List.copyOf(written);
    }

    public static VisitorsConfiguration defaultConfiguration() {
        return new VisitorsConfiguration(List.of("sethome", "setwarp"), SHIPPED_MOST_FEE);
    }

    public static VisitorsConfiguration load(ConfigurationNode root) {
        Objects.requireNonNull(root, "root must not be null");
        VisitorsConfiguration shipped = defaultConfiguration();
        double most = root.node("visitors", "fee", "most").getDouble(shipped.mostFee() / 100.0);
        long mostFee = java.math.BigDecimal.valueOf(Math.max(0, Math.min(most, 1e15)))
                .setScale(2, java.math.RoundingMode.DOWN)
                .movePointRight(2)
                .longValue();
        ConfigurationNode written = root.node("visitors", "blocked-commands");
        if (written.virtual()) {
            return new VisitorsConfiguration(shipped.blockedCommands(), mostFee);
        }
        List<String> commands = new ArrayList<>();
        for (ConfigurationNode line : written.childrenList()) {
            commands.add(line.getString(""));
        }
        return new VisitorsConfiguration(commands, mostFee);
    }

    public java.util.Optional<String> blocking(String line, java.util.function.Function<String, Set<String>> namesOf) {
        String typed = words(line);
        int space = typed.indexOf(' ');
        String label = space < 0 ? typed : typed.substring(0, space);
        String rest = space < 0 ? "" : typed.substring(space + 1);
        Set<String> typedNames = names(label, namesOf);
        for (String blocked : blockedCommands) {
            int gap = blocked.indexOf(' ');
            String blockedLabel = gap < 0 ? blocked : blocked.substring(0, gap);
            String blockedRest = gap < 0 ? "" : blocked.substring(gap + 1);
            boolean sameCommand = names(blockedLabel, namesOf).stream().anyMatch(typedNames::contains);
            boolean sameWords = blockedRest.isEmpty() || rest.equals(blockedRest) || rest.startsWith(blockedRest + " ");
            if (sameCommand && sameWords) {
                return java.util.Optional.of(blocked);
            }
        }
        return java.util.Optional.empty();
    }

    public java.util.Optional<String> blocking(String line) {
        return blocking(line, label -> Set.of(label));
    }

    private static Set<String> names(String label, java.util.function.Function<String, Set<String>> namesOf) {
        Set<String> names = new java.util.HashSet<>();
        Set<String> read = new java.util.HashSet<>(namesOf.apply(label));
        read.add(label);
        for (String name : read) {
            String lower = name.toLowerCase(Locale.ROOT);
            names.add(lower);
            int colon = lower.indexOf(':');
            if (colon >= 0) {
                names.add(lower.substring(colon + 1));
            }
        }
        return names;
    }

    private static String words(String line) {
        String plain = line.strip().toLowerCase(Locale.ROOT);
        if (plain.startsWith("/")) {
            plain = plain.substring(1);
        }
        return String.join(" ", plain.split("\\s+", -1)).strip();
    }
}
