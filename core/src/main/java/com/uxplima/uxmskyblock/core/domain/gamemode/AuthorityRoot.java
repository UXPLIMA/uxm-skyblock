package com.uxplima.uxmskyblock.core.domain.gamemode;

import java.util.Objects;
import java.util.regex.Pattern;

public record AuthorityRoot(Scope scope, String providerId, String key) {

    public static final String INSTANCE_PROVIDER = "uxm:instance";

    private static final Pattern NAMESPACED = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final int LONGEST_PROVIDER = 64;
    private static final int LONGEST_KEY = 128;

    public enum Scope {
        GAME_MODE_INSTANCE,
        MODE_OWNED
    }

    public AuthorityRoot {
        Objects.requireNonNull(scope, "scope must not be null");
        Objects.requireNonNull(providerId, "providerId must not be null");
        Objects.requireNonNull(key, "key must not be null");
        if (!NAMESPACED.matcher(providerId).matches() || providerId.length() > LONGEST_PROVIDER) {
            throw new IllegalArgumentException("a provider is a lowercase namespace and key: " + providerId);
        }
        if (key.isBlank() || key.length() > LONGEST_KEY) {
            throw new IllegalArgumentException("a root key is between 1 and 128 characters");
        }
        if ((scope == Scope.GAME_MODE_INSTANCE) != INSTANCE_PROVIDER.equals(providerId)) {
            throw new IllegalArgumentException("only an instance is held under " + INSTANCE_PROVIDER);
        }
    }

    public static AuthorityRoot instance(GameModeInstanceId instanceId) {
        Objects.requireNonNull(instanceId, "instanceId must not be null");
        return new AuthorityRoot(
                Scope.GAME_MODE_INSTANCE, INSTANCE_PROVIDER, instanceId.value().toString());
    }

    public static AuthorityRoot modeOwned(String providerId, String rootKey) {
        return new AuthorityRoot(Scope.MODE_OWNED, providerId, rootKey);
    }
}
