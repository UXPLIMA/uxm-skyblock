package com.uxplima.uxmskyblock.core.application.flag;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

import com.uxplima.uxmskyblock.core.application.island.IslandMutationLock;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;
import com.uxplima.uxmskyblock.core.domain.island.IslandMember;
import com.uxplima.uxmskyblock.core.domain.island.IslandPermission;
import org.jspecify.annotations.Nullable;

public final class IslandFlagService {

    public sealed interface FlagChange {
        record Changed(String flag, boolean enabled) implements FlagChange {}

        record UnknownFlag(String flag, String available) implements FlagChange {}

        record NotAllowed() implements FlagChange {}

        record IslandMissing() implements FlagChange {}
    }

    private final IslandStoragePort islandStoragePort;
    private final IslandMutationLock mutationLock;

    public IslandFlagService(IslandStoragePort islandStoragePort, IslandMutationLock mutationLock) {
        this.islandStoragePort = Objects.requireNonNull(islandStoragePort, "islandStoragePort must not be null");
        this.mutationLock = Objects.requireNonNull(mutationLock, "mutationLock must not be null");
    }

    public IslandFlagService(IslandStoragePort islandStoragePort) {
        this(islandStoragePort, new IslandMutationLock());
    }

    public Map<String, Boolean> flagsOf(Island island) {
        Objects.requireNonNull(island, "island must not be null");
        return new TreeMap<>(island.flags().values());
    }

    public String flagNames(Island island) {
        Objects.requireNonNull(island, "island must not be null");
        return String.join(
                ", ",
                flagsOf(island).keySet().stream()
                        .map(name -> name.toLowerCase(Locale.ROOT))
                        .toList());
    }

    public FlagChange toggle(Island island, ProfileId actorProfileId, String rawFlagName) {
        Objects.requireNonNull(island, "island must not be null");
        Objects.requireNonNull(actorProfileId, "actorProfileId must not be null");
        Objects.requireNonNull(rawFlagName, "rawFlagName must not be null");

        String flag = rawFlagName.toUpperCase(Locale.ROOT);
        if (!island.flags().values().containsKey(flag)) {
            return new FlagChange.UnknownFlag(rawFlagName.toLowerCase(Locale.ROOT), flagNames(island));
        }
        if (!mayModifySettings(island, actorProfileId)) {
            return new FlagChange.NotAllowed();
        }

        return mutationLock.inside(island.id(), () -> write(island.id(), flag, null));
    }

    public FlagChange set(Island island, ProfileId actorProfileId, String rawFlagName, boolean enabled) {
        Objects.requireNonNull(island, "island must not be null");
        Objects.requireNonNull(actorProfileId, "actorProfileId must not be null");
        Objects.requireNonNull(rawFlagName, "rawFlagName must not be null");

        String flag = rawFlagName.toUpperCase(Locale.ROOT);
        if (!island.flags().values().containsKey(flag)) {
            return new FlagChange.UnknownFlag(rawFlagName.toLowerCase(Locale.ROOT), flagNames(island));
        }
        if (!mayModifySettings(island, actorProfileId)) {
            return new FlagChange.NotAllowed();
        }

        return mutationLock.inside(island.id(), () -> write(island.id(), flag, enabled));
    }

    private FlagChange write(IslandId islandId, String flag, @Nullable Boolean enabled) {
        Optional<Island> optFresh = islandStoragePort.findIslandById(islandId);
        Optional<IslandLocation> optLocation = islandStoragePort.findLocationByIslandId(islandId);
        if (optFresh.isEmpty() || optLocation.isEmpty()) {
            return new FlagChange.IslandMissing();
        }

        Island fresh = optFresh.get();
        boolean target = enabled != null
                ? enabled
                : !Boolean.TRUE.equals(fresh.flags().values().get(flag));
        islandStoragePort.saveIsland(fresh.withFlags(fresh.flags().withFlag(flag, target)), optLocation.get());
        return new FlagChange.Changed(flag.toLowerCase(Locale.ROOT), target);
    }

    public Optional<Island> findIsland(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        return islandStoragePort.findIslandById(islandId);
    }

    private static boolean mayModifySettings(Island island, ProfileId profileId) {
        if (island.ownerProfileId().equals(profileId)) {
            return true;
        }
        IslandMember member = island.members().get(profileId);
        return member != null && member.role().permissions().contains(IslandPermission.SETTINGS_MODIFY);
    }
}
