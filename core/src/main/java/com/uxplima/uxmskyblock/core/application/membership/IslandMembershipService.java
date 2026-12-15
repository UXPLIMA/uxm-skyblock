package com.uxplima.uxmskyblock.core.application.membership;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToIntFunction;

import com.uxplima.uxmskyblock.core.application.island.IslandMutationLock;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.application.lock.KeyedMutationLock;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;
import com.uxplima.uxmskyblock.core.domain.island.IslandMember;
import com.uxplima.uxmskyblock.core.domain.island.IslandPermission;
import com.uxplima.uxmskyblock.core.domain.island.IslandRole;

public final class IslandMembershipService {

    private final MembershipInvites invitesFlow = new MembershipInvites(this);

    private final MembershipRoles roles = new MembershipRoles(this);

    public static final Duration DEFAULT_INVITE_TIMEOUT = Duration.ofMinutes(5);

    public record PendingInvite(IslandId islandId, ProfileId inviter, ProfileId target, Instant expiresAt) {

        public PendingInvite {
            Objects.requireNonNull(islandId, "islandId must not be null");
            Objects.requireNonNull(inviter, "inviter must not be null");
            Objects.requireNonNull(target, "target must not be null");
            Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        }
    }

    public sealed interface InviteOutcome {

        record Sent(ProfileId target, Instant expiresAt) implements InviteOutcome {}

        record NotAllowed() implements InviteOutcome {}

        record NoIsland() implements InviteOutcome {}

        record AlreadyAMember() implements InviteOutcome {}

        record AlreadyOnAnotherIsland() implements InviteOutcome {}

        record IslandFull(int allowed) implements InviteOutcome {}
    }

    public sealed interface JoinOutcome {

        record Joined(IslandId islandId) implements JoinOutcome {}

        record NoInvite() implements JoinOutcome {}

        record AlreadyOnAnIsland() implements JoinOutcome {}

        record IslandMissing() implements JoinOutcome {}

        record IslandFull(int allowed) implements JoinOutcome {}
    }

    public sealed interface RemovalOutcome {

        record Removed(IslandId islandId, ProfileId target) implements RemovalOutcome {}

        record NotAllowed() implements RemovalOutcome {}

        record NoIsland() implements RemovalOutcome {}

        record NotAMember() implements RemovalOutcome {}

        record CannotRemoveOwner() implements RemovalOutcome {}

        record OutOfReach() implements RemovalOutcome {}
    }

    public sealed interface RoleOutcome {

        record Changed(ProfileId target, String roleId) implements RoleOutcome {}

        record NotAllowed() implements RoleOutcome {}

        record NoIsland() implements RoleOutcome {}

        record NotAMember() implements RoleOutcome {}

        record UnknownRole(String roleId, String available) implements RoleOutcome {}

        record CannotChangeOwner() implements RoleOutcome {}

        record NotAssignable(String roleId, String available) implements RoleOutcome {}

        record OutOfReach() implements RoleOutcome {}
    }

    final IslandStoragePort islandStoragePort;
    final IslandMutationLock mutationLock;
    final ToIntFunction<IslandId> memberAllowance;
    final Duration inviteTimeout;
    final Clock clock;

    final Map<ProfileId, PendingInvite> invites = new ConcurrentHashMap<>();

    private volatile KeyedMutationLock<ProfileId> profileLock = new KeyedMutationLock<>();

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(IslandMembershipService.class.getName());

    private final List<java.util.function.Consumer<IslandId>> membersChanged =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    private final List<java.util.function.Consumer<IslandId>> rolesChanged =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    public IslandMembershipService(
            IslandStoragePort islandStoragePort,
            IslandMutationLock mutationLock,
            ToIntFunction<IslandId> memberAllowance,
            Duration inviteTimeout,
            Clock clock) {
        this.islandStoragePort = Objects.requireNonNull(islandStoragePort, "islandStoragePort must not be null");
        this.mutationLock = Objects.requireNonNull(mutationLock, "mutationLock must not be null");
        this.memberAllowance = Objects.requireNonNull(memberAllowance, "memberAllowance must not be null");
        this.inviteTimeout = Objects.requireNonNull(inviteTimeout, "inviteTimeout must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public IslandMembershipService(
            IslandStoragePort islandStoragePort,
            IslandMutationLock mutationLock,
            ToIntFunction<IslandId> memberAllowance) {
        this(islandStoragePort, mutationLock, memberAllowance, DEFAULT_INVITE_TIMEOUT, Clock.systemUTC());
    }

    public void shareProfileLock(KeyedMutationLock<ProfileId> lock) {
        this.profileLock = Objects.requireNonNull(lock, "lock must not be null");
    }

    public JoinOutcome accept(ProfileId target, PlayerUuid targetPlayerUuid) {
        Objects.requireNonNull(target, "target must not be null");
        Objects.requireNonNull(targetPlayerUuid, "targetPlayerUuid must not be null");
        JoinOutcome outcome = profileLock.inside(target, () -> invitesFlow.acceptInside(target, targetPlayerUuid));
        if (outcome instanceof JoinOutcome.Joined joined) {
            tellMembersChanged(joined.islandId());
        }
        return outcome;
    }

    public void whenMembersChanged(java.util.function.Consumer<IslandId> listener) {
        membersChanged.add(Objects.requireNonNull(listener, "listener must not be null"));
    }

    public void whenRolesChanged(java.util.function.Consumer<IslandId> listener) {
        rolesChanged.add(Objects.requireNonNull(listener, "listener must not be null"));
    }

    void tellRolesChanged(IslandId islandId) {
        tell(rolesChanged, islandId);
    }

    public void rolesChangedOn(IslandId islandId) {
        tellRolesChanged(Objects.requireNonNull(islandId, "islandId must not be null"));
    }

    private void tellMembersChanged(IslandId islandId) {
        tell(membersChanged, islandId);
    }

    private static void tell(List<java.util.function.Consumer<IslandId>> listeners, IslandId islandId) {
        for (java.util.function.Consumer<IslandId> listener : listeners) {
            try {
                listener.accept(islandId);
            } catch (RuntimeException e) {
                LOGGER.log(java.util.logging.Level.WARNING, e, () -> "A listener to island " + islandId + " failed.");
            }
        }
    }

    public boolean decline(ProfileId target) {
        Objects.requireNonNull(target, "target must not be null");
        return invitesFlow
                .pendingInvite(target)
                .map(invite -> invites.remove(target, invite))
                .orElse(false);
    }

    public RemovalOutcome kick(ProfileId actor, ProfileId target) {
        Objects.requireNonNull(actor, "actor must not be null");
        Objects.requireNonNull(target, "target must not be null");

        Optional<Island> optIsland = islandOf(actor);
        if (optIsland.isEmpty()) {
            return new RemovalOutcome.NoIsland();
        }
        Island island = optIsland.get();
        if (!may(island, actor, IslandPermission.MEMBER_KICK)) {
            return new RemovalOutcome.NotAllowed();
        }
        IslandMember removing = island.members().get(target);
        if (removing != null
                && !island.ownerProfileId().equals(target)
                && !outranks(island, actor, removing.role().weight())) {
            return new RemovalOutcome.OutOfReach();
        }
        return told(remove(island, target));
    }

    private RemovalOutcome told(RemovalOutcome outcome) {
        if (outcome instanceof RemovalOutcome.Removed removed) {
            tellMembersChanged(removed.islandId());
        }
        return outcome;
    }

    public RemovalOutcome leave(ProfileId profileId) {
        Objects.requireNonNull(profileId, "profileId must not be null");

        Optional<Island> optIsland = islandOf(profileId);
        if (optIsland.isEmpty()) {
            return new RemovalOutcome.NoIsland();
        }
        return told(remove(optIsland.get(), profileId));
    }

    public sealed interface PermissionOutcome {

        record Changed(String roleId, String permission, boolean allowed) implements PermissionOutcome {}

        record NotAllowed() implements PermissionOutcome {}

        record NoIsland() implements PermissionOutcome {}

        record UnknownRole(String roleId, String available) implements PermissionOutcome {}

        record UnknownPermission(String permission, String available) implements PermissionOutcome {}

        record CannotChangeOwnerRole() implements PermissionOutcome {}

        record OutOfReach() implements PermissionOutcome {}
    }

    public static String permissionNames() {
        return java.util.Arrays.stream(IslandPermission.values())
                .map(permission -> permission.name().toLowerCase(Locale.ROOT))
                .sorted()
                .reduce((left, right) -> left + ", " + right)
                .orElse("");
    }

    static Island withRole(Island island, IslandRole role) {
        Island updated = island.withRole(role);
        for (IslandMember member : island.members().values()) {
            if (member.role().id().equals(role.id())) {
                updated = updated.addMember(
                        new IslandMember(member.playerUuid(), member.profileId(), role, member.joinedAt()));
            }
        }
        return updated;
    }

    public List<IslandMember> members(IslandId islandId) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        return islandStoragePort
                .findIslandById(islandId)
                .map(island -> {
                    List<IslandMember> ordered =
                            new ArrayList<>(island.members().values());
                    ordered.sort(Comparator.comparingInt((IslandMember member) ->
                                    island.ownerProfileId().equals(member.profileId()) ? 0 : 1)
                            .thenComparing(IslandMember::joinedAt));
                    return ordered;
                })
                .orElseGet(List::of);
    }

    public Optional<String> assignableRoles(ProfileId actor) {
        Objects.requireNonNull(actor, "actor must not be null");
        return islandOf(actor).map(IslandMembershipService::assignableRoleNames);
    }

    public static String assignableRoleNames(Island island) {
        Objects.requireNonNull(island, "island must not be null");
        return island.roles().values().stream()
                .filter(role -> !role.isSystem())
                .map(role -> role.id().toLowerCase(Locale.ROOT))
                .sorted()
                .reduce((left, right) -> left + ", " + right)
                .orElse("");
    }

    public static String roleNames(Island island) {
        Objects.requireNonNull(island, "island must not be null");
        return island.roles().keySet().stream()
                .map(name -> name.toLowerCase(Locale.ROOT))
                .sorted()
                .reduce((left, right) -> left + ", " + right)
                .orElse("");
    }

    private RemovalOutcome remove(Island island, ProfileId target) {
        if (island.ownerProfileId().equals(target)) {
            return new RemovalOutcome.CannotRemoveOwner();
        }
        if (!island.isMember(target)) {
            return new RemovalOutcome.NotAMember();
        }
        return mutationLock.inside(island.id(), () -> {
            Optional<Island> optFresh = islandStoragePort.findIslandById(island.id());
            Optional<IslandLocation> optLocation = islandStoragePort.findLocationByIslandId(island.id());
            if (optFresh.isEmpty() || optLocation.isEmpty()) {
                return new RemovalOutcome.NoIsland();
            }
            Island fresh = optFresh.get();
            if (!fresh.isMember(target)) {
                return new RemovalOutcome.NotAMember();
            }
            islandStoragePort.saveIsland(fresh.removeMember(target), optLocation.get());
            invites.remove(target);
            return new RemovalOutcome.Removed(island.id(), target);
        });
    }

    Optional<Island> islandOf(ProfileId profileId) {
        return islandStoragePort.findIslandIdByProfileId(profileId).flatMap(islandStoragePort::findIslandById);
    }

    static boolean outranks(Island island, ProfileId actor, int weight) {
        if (island.ownerProfileId().equals(actor)) {
            return true;
        }
        IslandMember member = island.members().get(actor);
        return member != null && member.role().weight() > weight;
    }

    static boolean may(Island island, ProfileId profileId, IslandPermission permission) {
        if (island.ownerProfileId().equals(profileId)) {
            return true;
        }
        IslandMember member = island.members().get(profileId);
        return member != null && member.role().permissions().contains(permission);
    }

    public RoleOutcome setRole(ProfileId actor, ProfileId target, String rawRoleId) {
        return roles.setRole(actor, target, rawRoleId);
    }

    public PermissionOutcome setRolePermission(
            ProfileId actor, String rawRoleId, String rawPermission, boolean allowed) {
        return roles.setRolePermission(actor, rawRoleId, rawPermission, allowed);
    }

    public InviteOutcome invite(ProfileId actor, ProfileId target) {
        return invitesFlow.invite(actor, target);
    }

    public Optional<PendingInvite> pendingInvite(ProfileId target) {
        return invitesFlow.pendingInvite(target);
    }
}
