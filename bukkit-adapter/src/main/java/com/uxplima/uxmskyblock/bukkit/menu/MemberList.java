package com.uxplima.uxmskyblock.bukkit.menu;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmskyblock.bukkit.i18n.DurationText;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.core.application.island.IslandLocationService;
import com.uxplima.uxmskyblock.core.application.membership.IslandMembershipService;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.IslandMember;

public final class MemberList {

    public static final String SOURCE = "skyblock:members";

    public static final String ROLE_VERB = "skyblock:member-role";

    private final Messages messages;
    private final Function<UUID, Optional<ProfileId>> activeProfile;
    private final IslandLocationService locations;
    private final IslandMembershipService membership;
    private final Clock clock;

    public MemberList(
            Messages messages,
            Function<UUID, Optional<ProfileId>> activeProfile,
            IslandLocationService locations,
            IslandMembershipService membership,
            Clock clock) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.activeProfile = Objects.requireNonNull(activeProfile, "activeProfile must not be null");
        this.locations = Objects.requireNonNull(locations, "locations must not be null");
        this.membership = Objects.requireNonNull(membership, "membership must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public record Row(String uuid, String name, String role, String since, String state) {

        public Row {
            Objects.requireNonNull(uuid, "uuid must not be null");
            Objects.requireNonNull(name, "name must not be null");
            Objects.requireNonNull(role, "role must not be null");
            Objects.requireNonNull(since, "since must not be null");
            Objects.requireNonNull(state, "state must not be null");
        }

        public Map<String, String> words() {
            return Map.of("uuid", uuid, "name", name, "role", role, "since", since, "state", state);
        }
    }

    @FunctionalInterface
    public interface RolePicker {
        void pick(Player viewer, UUID member);
    }

    public void register(MenuBindings bindings, RolePicker picker) {
        Objects.requireNonNull(bindings, "bindings must not be null");
        Objects.requireNonNull(picker, "picker must not be null");
        bindings.list(
                SOURCE,
                ctx -> rows(ctx).stream()
                        .map(row -> new MenuRow(row.words(), row))
                        .toList());
        bindings.action(
                ROLE_VERB,
                ctx -> MenuRow.handle(ctx.context(), Row.class)
                        .ifPresent(row -> picker.pick(ctx.player(), UUID.fromString(row.uuid()))));
    }

    List<Row> rows(MenuContext ctx) {
        Player viewer = ctx.viewer();
        Optional<ProfileId> profile = activeProfile.apply(viewer.getUniqueId());
        if (profile.isEmpty()) {
            return List.of();
        }
        Instant now = clock.instant();
        List<Row> rows = new ArrayList<>();
        locations.findIslandId(profile.get()).ifPresent(island -> {
            for (IslandMember member : membership.members(island)) {
                rows.add(row(viewer, member, now));
            }
        });
        return List.copyOf(rows);
    }

    private Row row(Player viewer, IslandMember member, Instant now) {
        UUID uuid = member.playerUuid().value();
        String name = Bukkit.getOfflinePlayer(uuid).getName();
        Duration since = Duration.between(member.joinedAt(), now);
        boolean online = Bukkit.getPlayer(uuid) != null;
        return new Row(
                uuid.toString(),
                name == null ? uuid.toString().substring(0, 8) : name,
                messages.named(
                        viewer, "roles", member.role().id(), member.role().displayName()),
                DurationText.of(messages, viewer, since.isNegative() ? Duration.ZERO : since),
                messages.words(viewer, online ? "@menu.members.member.online" : "@menu.members.member.offline"));
    }
}
