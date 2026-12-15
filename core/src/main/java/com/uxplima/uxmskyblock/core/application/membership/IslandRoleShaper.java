package com.uxplima.uxmskyblock.core.application.membership;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import com.uxplima.uxmskyblock.core.application.island.IslandMutationLock;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;
import com.uxplima.uxmskyblock.core.domain.island.IslandMember;
import com.uxplima.uxmskyblock.core.domain.island.IslandPermission;
import com.uxplima.uxmskyblock.core.domain.island.IslandRole;

public final class IslandRoleShaper {

    public static final Pattern NAME = Pattern.compile("[a-z0-9_]{2,16}");

    static final int FIRST_WEIGHT = IslandRole.MEMBER.weight() + 1;

    private static final Set<String> RESERVED = Set.of("list", "create", "delete");

    public sealed interface Outcome {

        record Created(String roleId) implements Outcome {}

        record Deleted(String roleId, int moved) implements Outcome {}

        record NotOwner() implements Outcome {}

        record NoIsland() implements Outcome {}

        record BadName(String name) implements Outcome {}

        record Taken(String roleId) implements Outcome {}

        record LimitReached(int limit) implements Outcome {}

        record UnknownRole(String roleId, String available) implements Outcome {}

        record Shipped(String roleId) implements Outcome {}
    }

    private final IslandStoragePort islandStoragePort;
    private final IslandMutationLock mutationLock;
    private final Consumer<IslandId> rolesChanged;

    public IslandRoleShaper(
            IslandStoragePort islandStoragePort, IslandMutationLock mutationLock, Consumer<IslandId> rolesChanged) {
        this.islandStoragePort = Objects.requireNonNull(islandStoragePort, "islandStoragePort must not be null");
        this.mutationLock = Objects.requireNonNull(mutationLock, "mutationLock must not be null");
        this.rolesChanged = Objects.requireNonNull(rolesChanged, "rolesChanged must not be null");
    }

    public static boolean isOwnMade(IslandRole role) {
        return IslandRole.byId(role.id()).isEmpty();
    }

    public Outcome create(ProfileId actor, String rawName, int allowance) {
        Objects.requireNonNull(actor, "actor must not be null");
        Objects.requireNonNull(rawName, "rawName must not be null");
        String name = rawName.strip().toLowerCase(Locale.ROOT);
        if (!NAME.matcher(name).matches() || RESERVED.contains(name)) {
            return new Outcome.BadName(rawName.strip());
        }
        String roleId = name.toUpperCase(Locale.ROOT);
        Optional<Island> owned = ownedBy(actor);
        if (owned.isEmpty()) {
            return islandOf(actor).isEmpty() ? new Outcome.NoIsland() : new Outcome.NotOwner();
        }
        Outcome outcome = mutationLock.inside(owned.get().id(), () -> {
            Optional<Island> optFresh =
                    islandStoragePort.findIslandById(owned.get().id());
            Optional<IslandLocation> optLocation =
                    islandStoragePort.findLocationByIslandId(owned.get().id());
            if (optFresh.isEmpty() || optLocation.isEmpty()) {
                return new Outcome.NoIsland();
            }
            Island fresh = optFresh.get();
            if (fresh.roles().containsKey(roleId) || IslandRole.byId(roleId).isPresent()) {
                return new Outcome.Taken(name);
            }
            long made = fresh.roles().values().stream()
                    .filter(IslandRoleShaper::isOwnMade)
                    .count();
            if (made >= allowance) {
                return new Outcome.LimitReached(allowance);
            }
            IslandRole members = fresh.roles().getOrDefault(IslandRole.MEMBER.id(), IslandRole.MEMBER);
            Set<IslandPermission> permissions = EnumSet.noneOf(IslandPermission.class);
            permissions.addAll(members.permissions());
            int weight = FIRST_WEIGHT
                    + fresh.roles().values().stream()
                            .filter(IslandRoleShaper::isOwnMade)
                            .mapToInt(role -> role.weight() - FIRST_WEIGHT + 1)
                            .max()
                            .orElse(0);
            islandStoragePort.saveIsland(
                    fresh.withRole(new IslandRole(roleId, weight, name, permissions, false)), optLocation.get());
            return new Outcome.Created(name);
        });
        if (outcome instanceof Outcome.Created) {
            rolesChanged.accept(owned.get().id());
        }
        return outcome;
    }

    public Outcome delete(ProfileId actor, String rawRoleId) {
        Objects.requireNonNull(actor, "actor must not be null");
        Objects.requireNonNull(rawRoleId, "rawRoleId must not be null");
        String name = rawRoleId.strip().toLowerCase(Locale.ROOT);
        String roleId = name.toUpperCase(Locale.ROOT);
        Optional<Island> owned = ownedBy(actor);
        if (owned.isEmpty()) {
            return islandOf(actor).isEmpty() ? new Outcome.NoIsland() : new Outcome.NotOwner();
        }
        if (IslandRole.byId(roleId).isPresent()) {
            return new Outcome.Shipped(name);
        }
        Outcome outcome = mutationLock.inside(owned.get().id(), () -> {
            Optional<Island> optFresh =
                    islandStoragePort.findIslandById(owned.get().id());
            Optional<IslandLocation> optLocation =
                    islandStoragePort.findLocationByIslandId(owned.get().id());
            if (optFresh.isEmpty() || optLocation.isEmpty()) {
                return new Outcome.NoIsland();
            }
            Island fresh = optFresh.get();
            if (!fresh.roles().containsKey(roleId)) {
                return new Outcome.UnknownRole(name, ownMadeNames(fresh));
            }
            IslandRole members = fresh.roles().getOrDefault(IslandRole.MEMBER.id(), IslandRole.MEMBER);
            Island updated = fresh;
            int moved = 0;
            for (IslandMember member : fresh.members().values()) {
                if (member.role().id().equals(roleId)) {
                    updated = updated.addMember(
                            new IslandMember(member.playerUuid(), member.profileId(), members, member.joinedAt()));
                    moved++;
                }
            }
            islandStoragePort.saveIsland(updated.withoutRole(roleId), optLocation.get());
            return new Outcome.Deleted(name, moved);
        });
        if (outcome instanceof Outcome.Deleted) {
            rolesChanged.accept(owned.get().id());
        }
        return outcome;
    }

    static String ownMadeNames(Island island) {
        return island.roles().values().stream()
                .filter(IslandRoleShaper::isOwnMade)
                .map(role -> role.id().toLowerCase(Locale.ROOT))
                .sorted()
                .reduce((left, right) -> left + ", " + right)
                .orElse("-");
    }

    private Optional<Island> ownedBy(ProfileId actor) {
        return islandOf(actor).filter(island -> island.ownerProfileId().equals(actor));
    }

    private Optional<Island> islandOf(ProfileId profileId) {
        return islandStoragePort.findIslandIdByProfileId(profileId).flatMap(islandStoragePort::findIslandById);
    }
}
