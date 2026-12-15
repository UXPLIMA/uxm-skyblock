package com.uxplima.uxmskyblock.bukkit.bedrock;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.bukkit.Server;

import com.uxplima.uxmlib.bedrock.BedrockDetector;
import org.jspecify.annotations.Nullable;

public final class LateBedrockDetector implements BedrockDetector {

    private final Supplier<BedrockDetector> resolver;
    private volatile @Nullable BedrockDetector found;

    public LateBedrockDetector(Supplier<BedrockDetector> resolver) {
        this.resolver = Objects.requireNonNull(resolver, "resolver must not be null");
    }

    public static LateBedrockDetector forServer(Server server) {
        Objects.requireNonNull(server, "server must not be null");
        return new LateBedrockDetector(() -> BedrockDetector.forServer(server));
    }

    private BedrockDetector current() {
        BedrockDetector known = found;
        if (known != null) {
            return known;
        }
        BedrockDetector asked = resolver.get();
        if (asked != BedrockDetector.NONE) {
            found = asked;
        }
        return asked;
    }

    @Override
    public boolean isBedrock(UUID player) {
        return current().isBedrock(player);
    }

    @Override
    public Optional<String> xuid(UUID player) {
        return current().xuid(player);
    }

    @Override
    public String backend() {
        return current().backend();
    }
}
