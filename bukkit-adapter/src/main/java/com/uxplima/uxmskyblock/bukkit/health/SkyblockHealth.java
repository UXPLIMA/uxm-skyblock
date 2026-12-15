package com.uxplima.uxmskyblock.bukkit.health;

import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.uxplima.uxmlib.health.HealthCheck;
import com.uxplima.uxmlib.health.HealthResult;

public final class SkyblockHealth {

    private SkyblockHealth() {}

    public static HealthCheck storage(BooleanSupplier answers) {
        return check(
                "storage",
                () -> answers.getAsBoolean()
                        ? HealthResult.ok("the database answered")
                        : HealthResult.fail("the database did not answer: islands, banks and profiles cannot"
                                + " be read or written"));
    }

    public static HealthCheck windows(IntSupplier read) {
        return check("windows", () -> {
            int count = read.getAsInt();
            return count == 0
                    ? HealthResult.fail("no menu file was read: /is and every menu it opens show nothing")
                    : HealthResult.ok(count + " menu files read");
        });
    }

    public static HealthCheck placeholders(BooleanSupplier published) {
        return check(
                "placeholders",
                () -> published.getAsBoolean()
                        ? HealthResult.ok("published to PlaceholderAPI")
                        : HealthResult.warn("PlaceholderAPI is not on this server, so %uxmskyblock_...% reads"
                                + " nothing in other plugins; skyblock itself works"));
    }

    public static HealthCheck islandWorld(Supplier<Optional<String>> problem, BooleanSupplier loaded) {
        return check("island world", () -> {
            Optional<String> said = problem.get();
            if (said.isEmpty()) {
                return HealthResult.ok("loaded and empty");
            }
            return loaded.getAsBoolean() ? HealthResult.warn(said.get()) : HealthResult.fail(said.get());
        });
    }

    public static HealthCheck economy(BooleanSupplier available) {
        return check(
                "economy",
                () -> available.getAsBoolean()
                        ? HealthResult.ok("an economy plugin answers")
                        : HealthResult.warn("no economy plugin answers, so the island bank refuses every deposit"
                                + " and withdrawal"));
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
