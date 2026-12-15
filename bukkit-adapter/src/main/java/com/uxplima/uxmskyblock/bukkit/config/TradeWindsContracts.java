package com.uxplima.uxmskyblock.bukkit.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;

import org.bukkit.Material;

import com.uxplima.uxmlib.condition.action.ActionList;
import com.uxplima.uxmskyblock.core.application.tradewinds.Contract;
import com.uxplima.uxmskyblock.core.application.tradewinds.Port;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.serialize.SerializationException;

public record TradeWindsContracts(
        List<Contract> offered, Map<String, Reward> rewards, Map<String, String> previews, int atOnce) {

    public static final int SHIPPED_AT_ONCE = 3;

    public static final int MAX_AT_ONCE = 54;

    private static final Logger LOGGER = Logger.getLogger(TradeWindsContracts.class.getName());

    public static final TradeWindsContracts NONE = new TradeWindsContracts(List.of(), Map.of(), Map.of(), 1);

    public static final class Reward {

        public static final Reward NONE = new Reward(List.of(), List.of());

        private final List<String> delivererLines;
        private final List<String> memberLines;
        private final ActionList deliverer;
        private final ActionList members;

        public Reward(List<String> deliverer, List<String> members) {
            this.delivererLines = List.copyOf(deliverer);
            this.memberLines = List.copyOf(members);
            this.deliverer = EffectsConfiguration.parseAll("tradewinds contract reward.deliverer", delivererLines);
            this.members = EffectsConfiguration.parseAll("tradewinds contract reward.members", memberLines);
        }

        public ActionList deliverer() {
            return deliverer;
        }

        public ActionList members() {
            return members;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Reward that
                    && delivererLines.equals(that.delivererLines)
                    && memberLines.equals(that.memberLines);
        }

        @Override
        public int hashCode() {
            return Objects.hash(delivererLines, memberLines);
        }

        @Override
        public String toString() {
            return "Reward[deliverer=" + delivererLines + ", members=" + memberLines + "]";
        }
    }

    public TradeWindsContracts {
        offered = List.copyOf(offered);
        rewards = Map.copyOf(rewards);
        previews = Map.copyOf(previews);
        if (atOnce < 1 || atOnce > MAX_AT_ONCE) {
            throw new IllegalArgumentException("a vessel holds from 1 to " + MAX_AT_ONCE + " contracts at a time");
        }
    }

    public Reward rewardOf(String id) {
        return rewards.getOrDefault(id, Reward.NONE);
    }

    public Optional<String> previewOf(String id) {
        return Optional.ofNullable(previews.get(id));
    }

    static TradeWindsContracts read(ConfigurationNode ports, ConfigurationNode atOnce, List<Port> kept) {
        List<Contract> offered = new ArrayList<>();
        Map<String, Reward> rewards = new LinkedHashMap<>();
        Map<String, String> previews = new LinkedHashMap<>();
        for (ConfigurationNode port : ports.childrenList()) {
            String from = port.node("id").getString("");
            if (kept.stream().noneMatch(one -> one.id().equals(from))) {
                continue;
            }
            for (ConfigurationNode written : port.node("contracts").childrenList()) {
                String id = written.node("id").getString("");
                try {
                    Contract contract = contract(from, written, kept);
                    if (offered.stream().anyMatch(other -> other.id().equals(contract.id()))) {
                        throw new IllegalArgumentException("another contract is written under the same id");
                    }
                    rewards.put(contract.id(), reward(written.node("reward")));
                    String preview = written.node("preview").getString("");
                    if (!preview.isBlank()) {
                        previews.put(contract.id(), preview);
                    }
                    offered.add(contract);
                } catch (IllegalArgumentException | SerializationException e) {
                    LOGGER.warning(() -> "modules/tradewinds.conf port " + from + ", contract '" + id + "': "
                            + e.getMessage() + ". It is left out.");
                }
            }
        }
        int written = atOnce.getInt(SHIPPED_AT_ONCE);
        if (written < 1 || written > MAX_AT_ONCE) {
            LOGGER.warning(() -> "modules/tradewinds.conf contracts-at-once is " + written + ", not from 1 to "
                    + MAX_AT_ONCE + ", so " + SHIPPED_AT_ONCE + " is used.");
            return new TradeWindsContracts(offered, rewards, previews, SHIPPED_AT_ONCE);
        }
        return new TradeWindsContracts(offered, rewards, previews, written);
    }

    private static Contract contract(String from, ConfigurationNode written, List<Port> kept) {
        String item = written.node("item").getString("").toUpperCase(java.util.Locale.ROOT);
        Material material = Material.matchMaterial(item);
        if (material == null || material.isAir()) {
            throw new IllegalArgumentException("'" + item + "' is no item");
        }
        String to = written.node("to").getString("");
        if (kept.stream().noneMatch(one -> one.id().equals(to))) {
            throw new IllegalArgumentException("it is delivered to '" + to + "', which is no port of this file");
        }
        String within = written.node("within").getString("");
        Duration time;
        try {
            time = com.uxplima.uxmlib.common.Durations.parse(within.strip());
        } catch (RuntimeException unreadable) {
            throw new IllegalArgumentException("within is '" + within + "', which is no time", unreadable);
        }
        return new Contract(
                written.node("id").getString(""),
                from,
                material.name(),
                written.node("count").getInt(0),
                to,
                time);
    }

    private static Reward reward(ConfigurationNode node) throws SerializationException {
        if (node.virtual()) {
            return Reward.NONE;
        }
        return new Reward(
                node.node("deliverer").getList(String.class, List.of()),
                node.node("members").getList(String.class, List.of()));
    }
}
