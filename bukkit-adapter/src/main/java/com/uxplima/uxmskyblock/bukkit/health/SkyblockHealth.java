package com.uxplima.uxmskyblock.bukkit.health;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.uxplima.uxmlib.health.HealthCheck;
import com.uxplima.uxmlib.health.HealthResult;
import com.uxplima.uxmlib.text.message.MessageKey;
import com.uxplima.uxmskyblock.bukkit.world.IslandWorldCheck;

public final class SkyblockHealth {

    private SkyblockHealth() {}

    public static HealthCheck storage(BooleanSupplier answers) {
        return check(
                "storage",
                () -> answers.getAsBoolean()
                        ? HealthResult.ok(line("storage.answered"))
                        : HealthResult.fail(line("storage.silent")));
    }

    public static HealthCheck windows(IntSupplier read) {
        return check("windows", () -> {
            int count = read.getAsInt();
            return count == 0
                    ? HealthResult.fail(line("windows.none"))
                    : HealthResult.ok(line("windows.read"), "count", count);
        });
    }

    public static HealthCheck placeholders(BooleanSupplier published) {
        return check(
                "placeholders",
                () -> published.getAsBoolean()
                        ? HealthResult.ok(line("placeholders.published"))
                        : HealthResult.warn(line("placeholders.absent")));
    }

    public static HealthCheck islandWorld(String world, String plugin, Supplier<IslandWorldCheck.State> state) {
        return check("island_world", () -> switch (state.get()) {
            case FINE -> HealthResult.ok(line("island_world.fine"));
            case MISSING -> HealthResult.fail(line("island_world.missing"), "world", world);
            case TERRAIN -> HealthResult.warn(line("island_world.terrain"), "world", world, "plugin", plugin);
        });
    }

    public static HealthCheck economy(BooleanSupplier available) {
        return check(
                "economy",
                () -> available.getAsBoolean()
                        ? HealthResult.ok(line("economy.present"))
                        : HealthResult.warn(line("economy.absent")));
    }

    private static MessageKey line(String name) {
        return MessageKey.of("doctor." + name, "doctor." + name);
    }

    private static HealthCheck check(String name, Supplier<HealthResult> answer) {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(answer, "answer must not be null");
        return new HealthCheck() {
            @Override
            public String name() {
                return name;
            }

            @Override
            public HealthResult check() {
                return answer.get();
            }
        };
    }
}
