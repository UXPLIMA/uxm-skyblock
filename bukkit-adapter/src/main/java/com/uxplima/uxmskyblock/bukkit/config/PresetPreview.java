package com.uxplima.uxmskyblock.bukkit.config;

import java.time.Duration;
import java.util.Objects;

import com.uxplima.uxmlib.common.Durations;
import org.spongepowered.configurate.ConfigurationNode;

public record PresetPreview(
        boolean enabled,
        Duration time,
        int radius,
        Duration cooldown,
        Duration calm,
        String world,
        int x,
        int z,
        int y,
        int spacing) {

    public static final PresetPreview SHIPPED = new PresetPreview(
            true,
            Duration.ofSeconds(20),
            48,
            Duration.ofSeconds(30),
            Duration.ofSeconds(10),
            "",
            -1_000_000,
            -1_000_000,
            100,
            1024);

    public PresetPreview {
        Objects.requireNonNull(time, "time must not be null");
        Objects.requireNonNull(cooldown, "cooldown must not be null");
        Objects.requireNonNull(calm, "calm must not be null");
        world = Objects.requireNonNull(world, "world must not be null").strip();
        if (time.isNegative() || time.isZero()) {
            throw new IllegalArgumentException("a look lasts longer than nothing: " + time);
        }
        if (cooldown.isNegative() || calm.isNegative()) {
            throw new IllegalArgumentException("a cooldown is not below nothing: " + cooldown);
        }
        if (radius < 8) {
            throw new IllegalArgumentException("a spectator drifts at least eight blocks: " + radius);
        }
        if (spacing < 2 * radius) {
            throw new IllegalArgumentException("showrooms stand at least two radii apart: " + spacing);
        }
    }

    public int xOf(int index) {
        return Math.addExact(x, Math.multiplyExact(index, spacing));
    }

    public static PresetPreview load(ConfigurationNode node) {
        Objects.requireNonNull(node, "node must not be null");
        if (node.virtual()) {
            return SHIPPED;
        }
        PresetPreview shipped = SHIPPED;
        Duration time = duration(node.node("time"), shipped.time());
        Duration cooldown = duration(node.node("cooldown"), shipped.cooldown());
        Duration calm = duration(node.node("calm"), shipped.calm());
        try {
            return new PresetPreview(
                    node.node("enabled").getBoolean(shipped.enabled()),
                    time,
                    node.node("radius").getInt(shipped.radius()),
                    cooldown,
                    calm,
                    node.node("world").getString(shipped.world()),
                    node.node("x").getInt(shipped.x()),
                    node.node("z").getInt(shipped.z()),
                    node.node("y").getInt(shipped.y()),
                    node.node("spacing").getInt(shipped.spacing()));
        } catch (IllegalArgumentException wrong) {
            LOGGER.warning(() -> "presets.preview cannot stand as written (" + wrong.getMessage()
                    + "), so the shipped preview is used.");
            return shipped;
        }
    }

    private static Duration duration(ConfigurationNode node, Duration fallback) {
        String raw = node.getString();
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Durations.parse(raw.strip());
        } catch (RuntimeException unreadable) {
            LOGGER.warning(() -> "presets.preview." + node.key() + " is '" + raw + "', which is no time, so "
                    + fallback.toSeconds() + " seconds is used.");
            return fallback;
        }
    }

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(PresetPreview.class.getName());
}
