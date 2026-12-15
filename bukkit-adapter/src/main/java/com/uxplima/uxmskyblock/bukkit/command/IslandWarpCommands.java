package com.uxplima.uxmskyblock.bukkit.command;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import io.papermc.paper.command.brigadier.CommandSourceStack;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.uxplima.uxmlib.command.Cmd;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.menu.IslandWarpBrowseMenu;
import com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator;
import com.uxplima.uxmskyblock.bukkit.warp.BukkitSafeBlockInspector;
import com.uxplima.uxmskyblock.core.application.activity.ActivityFeedService;
import com.uxplima.uxmskyblock.core.application.island.IslandLocationService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.application.warp.IslandWarpService;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.warp.IslandClosedToVisitorsException;
import com.uxplima.uxmskyblock.core.domain.warp.IslandLockedException;
import com.uxplima.uxmskyblock.core.domain.warp.IslandWarp;
import com.uxplima.uxmskyblock.core.domain.warp.PlayerBannedFromIslandException;
import com.uxplima.uxmskyblock.core.domain.warp.UnsafeTeleportDestinationException;
import com.uxplima.uxmskyblock.core.domain.warp.WarpCategory;
import com.uxplima.uxmskyblock.core.domain.warp.WarpLocation;
import com.uxplima.uxmskyblock.core.domain.warp.WarpLockedException;
import com.uxplima.uxmskyblock.core.domain.warp.WarpName;
import org.jspecify.annotations.Nullable;

public final class IslandWarpCommands {

    private final WarpVisitVerbs visits = new WarpVisitVerbs(this);

    private final WarpEditVerbs edits = new WarpEditVerbs(this);

    private static final int PAGE_SIZE = 20;

    private final Supplier<@Nullable IslandWarpService> warpServiceProvider;
    final IslandLocationService islandLocationService;
    final SchedulerPort schedulerPort;
    final Messages messages;

    private volatile @Nullable IslandWarpBrowseMenu browseMenu;

    final IslandActivityLog activityLog = new IslandActivityLog();

    public void useBrowseMenu(@Nullable IslandWarpBrowseMenu browseMenu) {
        this.browseMenu = browseMenu;
    }

    public void useActivityFeed(@Nullable ActivityFeedService service) {
        this.activityLog.useService(service);
    }

    final @Nullable PlayerSessionCoordinator sessionCoordinator;

    public IslandWarpCommands(
            Supplier<@Nullable IslandWarpService> warpServiceProvider,
            IslandLocationService islandLocationService,
            SchedulerPort schedulerPort,
            Messages messages,
            @Nullable PlayerSessionCoordinator sessionCoordinator) {
        this.warpServiceProvider = Objects.requireNonNull(warpServiceProvider, "warpServiceProvider must not be null");
        this.islandLocationService =
                Objects.requireNonNull(islandLocationService, "islandLocationService must not be null");
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.sessionCoordinator = sessionCoordinator;
    }

    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return Cmd.literal("warp")
                .executes(this::executeList)
                .then(Cmd.literal("list").executes(this::executeList))
                .then(Cmd.literal("browse")
                        .executes(ctx -> executeBrowse(ctx, null))
                        .then(Cmd.argument("category", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    for (WarpCategory category : WarpCategory.values()) {
                                        builder.suggest(category.name().toLowerCase(java.util.Locale.ROOT));
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(this::executeBrowseInCategory)))
                .then(Cmd.literal("visit")
                        .then(Cmd.argument("owner", StringArgumentType.word())
                                .then(Cmd.argument("name", StringArgumentType.word())
                                        .executes(visits::executeVisitWarp))))
                .then(Cmd.literal("create")
                        .then(Cmd.argument("name", StringArgumentType.word())
                                .executes(ctx -> edits.executeCreate(ctx, WarpCategory.GENERAL))
                                .then(Cmd.argument("category", StringArgumentType.word())
                                        .executes(edits::executeCreateWithCategory))))
                .then(Cmd.literal("move")
                        .then(Cmd.argument("name", StringArgumentType.word()).executes(edits::executeMove)))
                .then(Cmd.literal("delete")
                        .then(Cmd.argument("name", StringArgumentType.word()).executes(edits::executeDelete)))
                .then(Cmd.literal("lock")
                        .then(Cmd.argument("name", StringArgumentType.word())
                                .executes(ctx -> edits.executeSetLock(ctx, true))))
                .then(Cmd.literal("unlock")
                        .then(Cmd.argument("name", StringArgumentType.word())
                                .executes(ctx -> edits.executeSetLock(ctx, false))))
                .then(Cmd.literal("category")
                        .then(Cmd.argument("name", StringArgumentType.word())
                                .then(Cmd.argument("category", StringArgumentType.word())
                                        .executes(edits::executeSetCategory))))
                .then(Cmd.argument("name", StringArgumentType.word()).executes(visits::executeGo));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildExplore(String verb) {
        return Cmd.literal(verb)
                .executes(ctx -> executeBrowse(ctx, null))
                .then(Cmd.argument("category", StringArgumentType.word()).executes(this::executeBrowseInCategory));
    }

    private int executeList(CommandContext<CommandSourceStack> ctx) {
        return onOwnIsland(ctx, (player, service, island) -> {
            List<IslandWarp> warps = service.getWarps(island.id());
            int allowed = service.getMaxAllowedWarps(island.id());
            onEntity(player, () -> {
                send(
                        player,
                        "warp.header",
                        Placeholder.unparsed("count", Integer.toString(warps.size())),
                        Placeholder.unparsed("max", Integer.toString(allowed)));
                if (warps.isEmpty()) {
                    send(player, "warp.empty");
                    return;
                }
                for (IslandWarp warp : warps) {
                    send(
                            player,
                            "warp.entry",
                            Placeholder.unparsed("name", warp.name().value()),
                            Placeholder.unparsed(
                                    "category",
                                    messages.named(
                                            player,
                                            "warp.categories",
                                            warp.category().name(),
                                            warp.category().name())),
                            Placeholder.unparsed(
                                    "state",
                                    messages.named(
                                            player,
                                            "warp.states",
                                            warp.isLocked() ? "locked" : "open",
                                            warp.isLocked() ? "locked" : "open")));
                }
            });
        });
    }

    private void visitFromTheDirectory(Player player, IslandWarpService service, IslandWarpBrowseMenu.Entry entry) {
        Optional<ProfileId> optProfile = activeProfile(player);
        if (optProfile.isEmpty()) {
            send(player, "error.session_not_active");
            return;
        }
        ProfileId profileId = optProfile.get();
        IslandId islandId = entry.warp().islandId();
        schedulerPort.async(() -> islandLocationService
                .findIsland(islandId)
                .ifPresentOrElse(
                        island -> visitResolvedIsland(
                                player,
                                service,
                                profileId,
                                island,
                                entry.ownerName(),
                                entry.warp().name().value()),
                        () -> onEntity(
                                player,
                                () -> send(
                                        player,
                                        "warp.island_unknown",
                                        Placeholder.unparsed("owner", entry.ownerName())))));
    }

    private int executeBrowseInCategory(CommandContext<CommandSourceStack> ctx) {
        String raw = StringArgumentType.getString(ctx, "category");
        for (WarpCategory category : WarpCategory.values()) {
            if (category.name().equalsIgnoreCase(raw)) {
                return executeBrowse(ctx, category);
            }
        }
        send(
                ctx.getSource().getSender(),
                "warp.unknown_category",
                Placeholder.unparsed("category", raw),
                Placeholder.unparsed("categories", categoryNames()));
        return Cmd.OK;
    }

    private int executeBrowse(CommandContext<CommandSourceStack> ctx, @Nullable WarpCategory only) {
        return withService(
                ctx,
                (player, service, profileId) -> schedulerPort.async(() -> {
                    List<IslandWarp> warps = only == null
                            ? service.getPublicWarps(PAGE_SIZE, 0)
                            : service.getPublicWarpsByCategory(only, PAGE_SIZE, 0);
                    Map<IslandId, String> ownerNames = new HashMap<>();
                    for (IslandWarp warp : warps) {
                        ownerNames.computeIfAbsent(warp.islandId(), this::ownerNameOf);
                    }
                    IslandWarpBrowseMenu window = this.browseMenu;
                    List<IslandWarpBrowseMenu.Entry> entries = window == null
                            ? List.of()
                            : IslandWarpBrowseMenu.entriesOf(warps, id -> ownerNames.getOrDefault(id, "?"));

                    onEntity(player, () -> {
                        if (only == null) {
                            send(player, "warp.browse_header");
                        } else {
                            send(
                                    player,
                                    "warp.browse_header_category",
                                    Placeholder.unparsed(
                                            "category",
                                            messages.named(player, "warp.categories", only.name(), only.name())));
                        }
                        if (warps.isEmpty()) {
                            send(player, "warp.browse_empty");
                            return;
                        }
                        if (window != null) {
                            window.show(player, entries, entry -> visitFromTheDirectory(player, service, entry));
                            return;
                        }
                        for (IslandWarp warp : warps) {
                            send(
                                    player,
                                    "warp.browse_entry",
                                    Placeholder.unparsed("name", warp.name().value()),
                                    Placeholder.unparsed("owner", ownerNames.getOrDefault(warp.islandId(), "?")),
                                    Placeholder.unparsed(
                                            "category",
                                            messages.named(
                                                    player,
                                                    "warp.categories",
                                                    warp.category().name(),
                                                    warp.category().name())));
                        }
                    });
                }));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildWarpLock() {
        return Cmd.literal("warplock")
                .then(Cmd.argument("name", StringArgumentType.word()).executes(ctx -> edits.executeSetLock(ctx, true)));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildWarpUnlock() {
        return Cmd.literal("warpunlock")
                .then(Cmd.argument("name", StringArgumentType.word())
                        .executes(ctx -> edits.executeSetLock(ctx, false)));
    }

    ProfileId ownerProfileOf(Island island, Player player) {
        return activeProfile(player).orElse(island.ownerProfileId());
    }

    public void visitResolvedIsland(
            Player player,
            IslandWarpService service,
            ProfileId profileId,
            Island island,
            String owner,
            String rawName) {
        IslandWarp warp;
        try {
            warp = service.resolveVisit(island, new PlayerUuid(player.getUniqueId()), profileId, WarpName.of(rawName));
        } catch (PlayerBannedFromIslandException banned) {
            onEntity(player, () -> send(player, "warp.visit_banned", Placeholder.unparsed("owner", owner)));
            return;
        } catch (IslandLockedException locked) {
            onEntity(player, () -> send(player, "warp.visit_locked", Placeholder.unparsed("owner", owner)));
            return;
        } catch (IslandClosedToVisitorsException closed) {
            onEntity(player, () -> send(player, "warp.visit_closed", Placeholder.unparsed("owner", owner)));
            return;
        } catch (WarpLockedException warpLocked) {
            onEntity(player, () -> send(player, "warp.visit_warp_locked", Placeholder.unparsed("name", rawName)));
            return;
        } catch (RuntimeException missing) {
            onEntity(player, () -> send(player, "warp.unknown", Placeholder.unparsed("name", rawName)));
            return;
        }

        travelToSafeSpot(player, service, warp, rawName);
    }

    private void travelToSafeSpot(Player player, IslandWarpService service, IslandWarp warp, String rawName) {
        WarpLocation requested = warp.location();
        schedulerPort.onRegion(
                requested.worldName(),
                (int) Math.floor(requested.x()) >> 4,
                (int) Math.floor(requested.z()) >> 4,
                () -> {
                    WarpLocation safe;
                    try {
                        safe = service.safeSpotFor(warp, new BukkitSafeBlockInspector());
                    } catch (UnsafeTeleportDestinationException unsafe) {
                        onEntity(player, () -> send(player, "teleport.unsafe_destination"));
                        return;
                    }
                    onEntity(player, () -> {
                        org.bukkit.World world = org.bukkit.Bukkit.getWorld(safe.worldName());
                        if (world == null) {
                            send(player, "warp.world_unloaded", Placeholder.unparsed("world", safe.worldName()));
                            return;
                        }
                        Location target = new Location(world, safe.x(), safe.y(), safe.z(), safe.yaw(), safe.pitch());
                        var unused = player.teleportAsync(target);
                        send(player, "warp.travelled", Placeholder.unparsed("name", rawName));
                    });
                });
    }

    private String ownerNameOf(IslandId islandId) {
        return islandLocationService
                .findIsland(islandId)
                .map(island -> {
                    String name = org.bukkit.Bukkit.getOfflinePlayer(
                                    island.ownerPlayerUuid().value())
                            .getName();
                    return name == null ? islandId.value().toString() : name;
                })
                .orElseGet(() -> islandId.value().toString());
    }

    static String categoryNames() {
        StringBuilder out = new StringBuilder();
        for (WarpCategory category : WarpCategory.values()) {
            if (out.length() > 0) {
                out.append(", ");
            }
            out.append(category.name().toLowerCase(Locale.ROOT));
        }
        return out.toString();
    }

    @FunctionalInterface
    interface IslandAction {
        void run(Player player, IslandWarpService service, Island island);
    }

    @FunctionalInterface
    interface ServiceAction {
        void run(Player player, IslandWarpService service, ProfileId profileId);
    }

    int withService(CommandContext<CommandSourceStack> ctx, ServiceAction action) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            send(ctx.getSource().getSender(), "error.players_only");
            return Cmd.OK;
        }
        IslandWarpService service = warpServiceProvider.get();
        if (service == null) {
            send(player, "warp.disabled");
            return Cmd.OK;
        }
        Optional<ProfileId> optProfile = activeProfile(player);
        if (optProfile.isEmpty()) {
            send(player, "error.session_not_active");
            return Cmd.OK;
        }
        action.run(player, service, optProfile.get());
        return Cmd.OK;
    }

    int onOwnIsland(CommandContext<CommandSourceStack> ctx, IslandAction action) {
        return withService(
                ctx,
                (player, service, profileId) -> schedulerPort.async(() -> {
                    Optional<IslandId> optIslandId = islandLocationService.findIslandId(profileId);
                    if (optIslandId.isEmpty()) {
                        onEntity(player, () -> send(player, "error.no_island"));
                        return;
                    }
                    Optional<Island> optIsland = islandLocationService.findIsland(optIslandId.get());
                    if (optIsland.isEmpty()) {
                        onEntity(player, () -> send(player, "error.no_island"));
                        return;
                    }
                    action.run(player, service, optIsland.get());
                }));
    }

    void onEntity(Player player, Runnable work) {
        schedulerPort.onEntity(new PlayerUuid(player.getUniqueId()), () -> {
            if (player.isOnline()) {
                work.run();
            }
        });
    }

    Optional<ProfileId> activeProfile(Player player) {
        if (sessionCoordinator == null) {
            return Optional.empty();
        }
        return sessionCoordinator.activeProfile(player.getUniqueId());
    }

    void send(Audience audience, String key, TagResolver... resolvers) {
        Component line = messages.render(audience, key, resolvers);
        if (audience instanceof Player player) {
            schedulerPort.onEntity(new PlayerUuid(player.getUniqueId()), () -> {
                if (player.isOnline()) {
                    player.sendMessage(line);
                }
            });
        } else {
            audience.sendMessage(line);
        }
    }
}
