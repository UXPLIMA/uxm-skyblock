package com.uxplima.uxmskyblock.bukkit.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import com.uxplima.uxmlib.menu.runtime.MenuHolder;
import com.uxplima.uxmlib.menu.spec.MenuSpec;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.core.application.island.IslandLocationService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandMember;
import com.uxplima.uxmskyblock.core.domain.island.IslandPermission;
import com.uxplima.uxmskyblock.core.domain.island.IslandRole;
import org.jspecify.annotations.Nullable;

public final class RoleWindows {

    static final String ROLES_FILE = "island-roles";
    static final String PERMISSIONS_FILE = "island-role-permissions";
    static final String MEMBER_FILE = "island-member-role";

    static final String ROLES = "skyblock:roles";
    static final String PERMISSIONS = "skyblock:role-permissions";
    static final String MEMBER_ROLES = "skyblock:member-roles";

    static final String OWN_MADE = "skyblock:role-own-made";

    static final String DELETE = "skyblock:role-delete";

    private final SkyblockMenuEngine engine;
    private final Messages messages;
    private final Function<UUID, Optional<ProfileId>> activeProfile;
    private final IslandLocationService locations;
    private final SchedulerPort scheduler;
    private final UnaryOperator<String> typed;
    private final Map<UUID, Shown> shown = new ConcurrentHashMap<>();
    private final Set<UUID> showAgain = ConcurrentHashMap.newKeySet();

    record RoleEntry(String roleId) {}

    record PermissionEntry(String roleId, IslandPermission permission, boolean allowed) {}

    record MemberRoleEntry(String member, String roleId) {}

    private record Shown(IslandId island, String file, String about) {}

    public RoleWindows(
            SkyblockMenuEngine engine,
            Messages messages,
            Function<UUID, Optional<ProfileId>> activeProfile,
            IslandLocationService locations,
            SchedulerPort scheduler,
            UnaryOperator<String> typed) {
        this.engine = Objects.requireNonNull(engine, "engine must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.activeProfile = Objects.requireNonNull(activeProfile, "activeProfile must not be null");
        this.locations = Objects.requireNonNull(locations, "locations must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.typed = Objects.requireNonNull(typed, "typed must not be null");
    }

    public void register() {
        engine.handedList(ROLES);
        engine.handedList(PERMISSIONS);
        engine.handedList(MEMBER_ROLES);
        engine.action("skyblock:permissions", ctx -> show(ctx.player(), ROLES_FILE, "", true));
        engine.action(
                "skyblock:role-edit",
                ctx -> MenuRow.handle(ctx.context(), RoleEntry.class)
                        .ifPresent(entry -> show(ctx.player(), PERMISSIONS_FILE, entry.roleId(), true)));
        engine.action(
                "skyblock:role-permission",
                ctx -> MenuRow.handle(ctx.context(), PermissionEntry.class)
                        .ifPresent(entry -> change(
                                ctx.player(),
                                "permissions " + lower(entry.roleId()) + " "
                                        + lower(entry.permission().name()) + " " + (entry.allowed() ? "off" : "on"))));
        engine.bindings()
                .condition(OWN_MADE, (ctx, args) -> "yes".equals(ctx.arguments().get("role_own")));
        engine.action(DELETE, ctx -> {
            String roleId = ctx.context().arguments().get("role_id");
            if (roleId != null && !roleId.isBlank()) {
                change(ctx.player(), "permissions delete " + roleId);
            }
        });
        engine.action(
                "skyblock:member-role-give",
                ctx -> MenuRow.handle(ctx.context(), MemberRoleEntry.class)
                        .ifPresent(
                                entry -> change(ctx.player(), "role " + entry.member() + " " + lower(entry.roleId()))));
    }

    private void change(Player viewer, String line) {
        Inventory top = viewer.getOpenInventory().getTopInventory();
        if (top == null || !(top.getHolder() instanceof MenuHolder)) {
            showAgain.add(viewer.getUniqueId());
        }
        viewer.performCommand(typed.apply(line));
    }

    public boolean openRoles(Player viewer) {
        if (!engine.has(ROLES_FILE)) {
            return false;
        }
        show(viewer, ROLES_FILE, "", true);
        return true;
    }

    public void pickRole(Player viewer, UUID member) {
        show(viewer, MEMBER_FILE, member.toString(), true);
    }

    public void rolesChanged(IslandId island) {
        shown.forEach((viewer, window) -> {
            if (!window.island().equals(island)) {
                return;
            }
            Player player = Bukkit.getPlayer(viewer);
            if (player == null) {
                shown.remove(viewer, window);
                return;
            }
            show(player, window.file(), window.about(), showAgain.remove(viewer));
        });
    }

    private void show(Player viewer, String file, String about, boolean open) {
        UUID uuid = viewer.getUniqueId();
        scheduler.async(() -> {
            Optional<IslandId> islandId = activeProfile.apply(uuid).flatMap(locations::findIslandId);
            Optional<Island> island = islandId.flatMap(locations::findIsland);
            scheduler.onEntity(uuid, () -> {
                if (!viewer.isOnline()) {
                    return;
                }
                if (island.isEmpty()) {
                    if (open) {
                        messages.send(viewer, "error.no_island");
                    }
                    return;
                }
                Optional<Window> drawn = drawn(viewer, island.get(), file, about);
                boolean gone = drawn.isEmpty() && PERMISSIONS_FILE.equals(file);
                if (gone && !open && !engine.showing(viewer, PERMISSIONS_FILE)) {
                    shown.remove(uuid);
                    return;
                }
                String showing = gone ? ROLES_FILE : file;
                String showingAbout = gone ? "" : about;
                boolean opening = open || gone;
                (gone ? drawn(viewer, island.get(), ROLES_FILE, "") : drawn).ifPresent(window -> {
                    shown.put(uuid, new Shown(island.get().id(), showing, showingAbout));
                    if (!opening) {
                        engine.redraw(viewer, showing, window.lists());
                    } else if (!engine.open(viewer, showing, window.values(), window.lists())) {
                        viewer.performCommand(typed.apply(window.fallback()));
                    }
                });
            });
        });
    }

    record Window(Map<String, String> values, Map<String, List<?>> lists, String fallback) {}

    Optional<Window> drawn(Player viewer, Island island, String file, String about) {
        return switch (file) {
            case ROLES_FILE ->
                Optional.of(new Window(Map.of(), Map.of(ROLES, roleRows(viewer, island)), "permissions"));
            case PERMISSIONS_FILE ->
                Optional.ofNullable(island.roles().get(about))
                        .map(role -> new Window(
                                Map.of(
                                        "role", roleName(viewer, role),
                                        "role_id", lower(role.id()),
                                        "role_own",
                                                com.uxplima.uxmskyblock.core.application.membership.IslandRoleShaper
                                                                .isOwnMade(role)
                                                        ? "yes"
                                                        : "no"),
                                Map.of(PERMISSIONS, permissionRows(viewer, role)),
                                "permissions"));
            case MEMBER_FILE -> memberWindow(viewer, island, about);
            default -> Optional.empty();
        };
    }

    List<MenuRow> roleRows(Player viewer, Island island) {
        Map<String, String> icons = iconsOf(ROLES_FILE);
        List<MenuRow> rows = new ArrayList<>();
        for (IslandRole role : byWeight(island)) {
            if (role.id().equals(IslandRole.OWNER.id())) {
                continue;
            }
            rows.add(new MenuRow(
                    Map.of(
                            "role_name", roleName(viewer, role),
                            "allowed", Integer.toString(role.permissions().size()),
                            "total", Integer.toString(IslandPermission.values().length),
                            "material", iconFor(icons, role.id())),
                    new RoleEntry(role.id())));
        }
        return rows;
    }

    List<MenuRow> permissionRows(Player viewer, IslandRole role) {
        Map<String, String> icons = iconsOf(PERMISSIONS_FILE);
        List<MenuRow> rows = new ArrayList<>();
        for (IslandPermission permission : IslandPermission.values()) {
            boolean allowed = role.permissions().contains(permission);
            rows.add(new MenuRow(
                    Map.of(
                            "permission", messages.named(viewer, "permissions", permission.name(), permission.name()),
                            "status",
                                    messages.words(
                                            viewer,
                                            allowed
                                                    ? "@menu.role_permissions.allowed"
                                                    : "@menu.role_permissions.denied"),
                            "colour", allowed ? "good" : "bad",
                            "material", iconFor(icons, permission.name())),
                    new PermissionEntry(role.id(), permission, allowed)));
        }
        return rows;
    }

    private Optional<Window> memberWindow(Player viewer, Island island, String about) {
        Optional<IslandMember> member = island.members().values().stream()
                .filter(candidate -> candidate.playerUuid().value().toString().equals(about))
                .findFirst();
        if (member.isEmpty()) {
            return Optional.empty();
        }
        if (member.get().profileId().equals(island.ownerProfileId())) {
            messages.send(viewer, "member.owner_role_stays");
            return Optional.empty();
        }
        String name = Optional.ofNullable(
                        Bukkit.getOfflinePlayer(member.get().playerUuid().value())
                                .getName())
                .orElse(about);
        return Optional.of(new Window(
                Map.of("player", name),
                Map.of(MEMBER_ROLES, memberRoleRows(viewer, island, member.get(), name)),
                "role " + name));
    }

    List<MenuRow> memberRoleRows(Player viewer, Island island, IslandMember member, String name) {
        Map<String, String> icons = iconsOf(MEMBER_FILE);
        List<MenuRow> rows = new ArrayList<>();
        for (IslandRole role : byWeight(island)) {
            if (role.isSystem()) {
                continue;
            }
            boolean holds = role.id().equals(member.role().id());
            rows.add(new MenuRow(
                    Map.of(
                            "role_name", roleName(viewer, role),
                            "holds",
                                    messages.words(
                                            viewer, holds ? "@menu.member_role.holds" : "@menu.member_role.free"),
                            "colour", holds ? "good" : "rank",
                            "material", iconFor(icons, role.id())),
                    new MemberRoleEntry(name, role.id())));
        }
        return rows;
    }

    private String roleName(Player viewer, IslandRole role) {
        return messages.named(viewer, "roles", role.id(), role.displayName());
    }

    private Map<String, String> iconsOf(String file) {
        return engine.spec(file).map(MenuSpec::placeholders).orElse(Map.of());
    }

    private static String iconFor(Map<String, String> icons, String id) {
        String own = icons.get("icon_" + lower(id));
        return own != null ? own : icons.getOrDefault("icon_default", "");
    }

    private static List<IslandRole> byWeight(Island island) {
        return island.roles().values().stream()
                .sorted(Comparator.comparingInt(IslandRole::weight).reversed())
                .toList();
    }

    private static String lower(String id) {
        return id.toLowerCase(Locale.ROOT);
    }

    @Nullable String shownTo(UUID viewer) {
        Shown window = shown.get(viewer);
        return window == null ? null : window.file() + " " + window.about();
    }
}
