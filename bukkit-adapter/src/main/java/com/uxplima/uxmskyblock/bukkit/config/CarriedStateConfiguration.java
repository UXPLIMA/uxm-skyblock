package com.uxplima.uxmskyblock.bukkit.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;

import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.serialize.SerializationException;

public record CarriedStateConfiguration(boolean enabled, Map<String, List<String>> groups, Keeps keeps) {

    private static final Logger LOGGER = Logger.getLogger(CarriedStateConfiguration.class.getName());

    public record Keeps(
            boolean inventory,
            boolean enderChest,
            boolean experience,
            boolean health,
            boolean hunger,
            boolean effects,
            boolean advancements) {

        public static final Keeps ALL = new Keeps(true, true, true, true, true, true, true);

        public com.uxplima.uxmskyblock.core.domain.inventory.CarriedParts parts() {
            return new com.uxplima.uxmskyblock.core.domain.inventory.CarriedParts(
                    inventory, enderChest, experience, health, hunger, effects, advancements);
        }
    }

    public static final CarriedStateConfiguration SHIPPED = new CarriedStateConfiguration(true, Map.of(), Keeps.ALL);

    public CarriedStateConfiguration {
        Objects.requireNonNull(groups, "groups must not be null");
        Objects.requireNonNull(keeps, "keeps must not be null");
        Map<String, List<String>> copy = new LinkedHashMap<>();
        groups.forEach((name, worlds) -> copy.put(name, List.copyOf(worlds)));
        groups = java.util.Collections.unmodifiableMap(copy);
    }

    public static CarriedStateConfiguration defaultConfiguration() {
        return SHIPPED;
    }

    public Optional<String> groupOf(String world, List<String> presetWorlds) {
        if (groups.isEmpty()) {
            return presetWorlds.contains(world) ? Optional.of(world) : Optional.empty();
        }
        for (Map.Entry<String, List<String>> group : groups.entrySet()) {
            if (group.getValue().contains(world)) {
                return Optional.of(group.getKey());
            }
        }
        return Optional.empty();
    }

    public static CarriedStateConfiguration load(ConfigurationNode root) {
        Objects.requireNonNull(root, "root must not be null");
        Map<String, List<String>> groups = new LinkedHashMap<>();
        root.node("groups").childrenMap().entrySet().stream()
                .sorted(Map.Entry.comparingByKey(java.util.Comparator.comparing(String::valueOf)))
                .forEach(entry -> {
                    String name = String.valueOf(entry.getKey());
                    List<String> worlds = new ArrayList<>();
                    try {
                        for (String world : entry.getValue().getList(String.class, List.of())) {
                            if (world.isBlank()) {
                                continue;
                            }
                            if (groups.values().stream().anyMatch(named -> named.contains(world))) {
                                LOGGER.warning(() -> "modules/player-state.conf names the world " + world
                                        + " in more than one group; it stays in the first.");
                                continue;
                            }
                            worlds.add(world);
                        }
                    } catch (SerializationException e) {
                        LOGGER.warning(
                                () -> "modules/player-state.conf: the group " + name + " is not a list of worlds.");
                    }
                    if (!worlds.isEmpty()) {
                        groups.put(name, worlds);
                    }
                });
        ConfigurationNode keeps = root.node("keeps");
        Keeps all = Keeps.ALL;
        return new CarriedStateConfiguration(
                root.node("enabled").getBoolean(SHIPPED.enabled()),
                groups,
                new Keeps(
                        keeps.node("inventory").getBoolean(all.inventory()),
                        keeps.node("ender-chest").getBoolean(all.enderChest()),
                        keeps.node("experience").getBoolean(all.experience()),
                        keeps.node("health").getBoolean(all.health()),
                        keeps.node("hunger").getBoolean(all.hunger()),
                        keeps.node("effects").getBoolean(all.effects()),
                        keeps.node("advancements").getBoolean(all.advancements())));
    }
}
