package com.uxplima.uxmskyblock.bukkit.command;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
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
import com.uxplima.uxmskyblock.bukkit.config.HomeConfiguration;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator;
import com.uxplima.uxmskyblock.core.application.home.HomeService;
import com.uxplima.uxmskyblock.core.application.island.IslandLocationService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.home.Home;
import com.uxplima.uxmskyblock.core.domain.home.HomeScope;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import org.jspecify.annotations.Nullable;

public final class IslandHomeCommands {

    private CommandWindows windows = CommandWindows.none();

    void useWindows(CommandWindows windows) {
        this.windows = java.util.Objects.requireNonNull(windows, "windows must not be null");
    }

    private Supplier<com.uxplima.uxmskyblock.bukkit.menu.@Nullable HomeList> homeList = () -> null;

    void useHomeList(Supplier<com.uxplima.uxmskyblock.bukkit.menu.@Nullable HomeList> homeList) {
        this.homeList = Objects.requireNonNull(homeList, "homeList must not be null");
    }

    private final Supplier<@Nullable HomeService> homeServiceProvider;
    private final IslandLocationService islandLocationService;
    private final SchedulerPort schedulerPort;
    private final HomeConfiguration configuration;
    private final Messages messages;
    private final @Nullable PlayerSessionCoordinator sessionCoordinator;

    public IslandHomeCommands(
            Supplier<@Nullable HomeService> homeServiceProvider,
            IslandLocationService islandLocationService,
            SchedulerPort schedulerPort,
            HomeConfiguration configuration,
            Messages messages,
            @Nullable PlayerSessionCoordinator sessionCoordinator) {
        this.homeServiceProvider = Objects.requireNonNull(homeServiceProvider, "homeServiceProvider must not be null");
        this.islandLocationService =
                Objects.requireNonNull(islandLocationService, "islandLocationService must not be null");
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.configuration = Objects.requireNonNull(configuration, "configuration must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.sessionCoordinator = sessionCoordinator;
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildSetHome() {
        return Cmd.literal("sethome")
                .then(Cmd.argument("name", StringArgumentType.word()).executes(this::executeSetHome));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildNamedHome() {
        return Cmd.literal("homes")
                .executes(ctx -> windows.openOr(ctx, "island-homes", this::executeListHomes))
                .then(Cmd.literal("list").executes(this::executeListHomes));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildDeleteHome() {
        return Cmd.literal("delhome")
                .then(Cmd.argument("name", StringArgumentType.word()).executes(this::executeDeleteHome));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildTravelHome() {
        return Cmd.literal("gohome")
                .then(Cmd.argument("name", StringArgumentType.word()).executes(this::executeTravelHome));
    }

    private int executeSetHome(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player standing)) {
            send(ctx.getSource().getSender(), "error.players_only");
            return Cmd.OK;
        }
        Location at = standing.getLocation();
        if (at == null || at.getWorld() == null) {
            send(standing, "home.location_unreadable");
            return Cmd.OK;
        }
        String worldName = at.getWorld().getName();
        double x = at.getX();
        double y = at.getY();
        double z = at.getZ();
        float yaw = at.getYaw();
        float pitch = at.getPitch();
        int allowance = configuration.allowanceFor(standing::hasPermission);
        com.uxplima.uxmskyblock.core.domain.home.HomePlacementPolicy placement = configuration.placement();
        com.uxplima.uxmskyblock.core.domain.dimension.DimensionId dimension = dimensionOf(at.getWorld());
        boolean permitted =
                placement.permissionFor(dimension).map(standing::hasPermission).orElse(true);

        return withHome(ctx, (player, service, profileId) -> {
            String name = StringArgumentType.getString(ctx, "name");
            Optional<IslandId> optIsland = islandLocationService.findIslandId(profileId);
            if (optIsland.isEmpty()) {
                send(player, "error.no_island");
                return;
            }
            boolean onOwnIsland = islandLocationService
                    .findLocation(optIsland.get())
                    .filter(island ->
                            dimension.equals(com.uxplima.uxmskyblock.core.domain.dimension.DimensionId.OVERWORLD)
                                    ? island.worldName().equals(worldName)
                                    : true)
                    .map(island -> island.bounds().contains((int) Math.floor(x), (int) Math.floor(z)))
                    .orElse(false);
            com.uxplima.uxmskyblock.core.domain.home.HomePlacementPolicy.Verdict verdict =
                    placement.check(dimension, gameModes.apply(profileId), permitted, onOwnIsland);
            if (verdict != com.uxplima.uxmskyblock.core.domain.home.HomePlacementPolicy.Verdict.ALLOWED) {
                send(player, refusalKey(verdict));
                return;
            }
            HomeService.SetHomeResult result = service.setHome(
                    profileId, optIsland.get(), name, HomeScope.PERSONAL, worldName, x, y, z, yaw, pitch, allowance);

            switch (result) {
                case HomeService.SetHomeResult.Success success ->
                    send(
                            player,
                            "home.set",
                            Placeholder.unparsed("name", success.home().name()));
                case HomeService.SetHomeResult.LimitExceeded limit ->
                    send(
                            player,
                            "home.limit_reached",
                            Placeholder.unparsed("current", Integer.toString(limit.currentCount())),
                            Placeholder.unparsed("max", Integer.toString(limit.maxAllowed())));
            }
        });
    }

    private java.util.function.Function<ProfileId, com.uxplima.uxmskyblock.core.domain.gamemode.GameModeType>
            gameModes = profile -> com.uxplima.uxmskyblock.core.domain.gamemode.GameModeType.SKYBLOCK;

    public void useGameModes(
            java.util.function.Function<ProfileId, com.uxplima.uxmskyblock.core.domain.gamemode.GameModeType>
                    gameModes) {
        this.gameModes = java.util.Objects.requireNonNull(gameModes, "gameModes must not be null");
    }

    private static com.uxplima.uxmskyblock.core.domain.dimension.DimensionId dimensionOf(World world) {
        return switch (world.getEnvironment()) {
            case NETHER -> com.uxplima.uxmskyblock.core.domain.dimension.DimensionId.THE_NETHER;
            case THE_END -> com.uxplima.uxmskyblock.core.domain.dimension.DimensionId.THE_END;
            default -> com.uxplima.uxmskyblock.core.domain.dimension.DimensionId.OVERWORLD;
        };
    }

    private static String refusalKey(com.uxplima.uxmskyblock.core.domain.home.HomePlacementPolicy.Verdict verdict) {
        return switch (verdict) {
            case MODE_DISABLED -> "home.mode_disabled";
            case DIMENSION_NOT_ALLOWED -> "home.dimension_not_allowed";
            case NO_PERMISSION -> "home.dimension_no_permission";
            case OUTSIDE_ISLAND -> "home.outside_island";
            case ALLOWED -> "home.set";
        };
    }

    private int executeTravelHome(CommandContext<CommandSourceStack> ctx) {
        return withHome(ctx, (player, service, profileId) -> {
            String name = StringArgumentType.getString(ctx, "name");
            Optional<Home> optHome = service.getHome(profileId, name);
            if (optHome.isEmpty()) {
                send(player, "home.unknown", Placeholder.unparsed("name", name));
                return;
            }
            Home home = optHome.get();
            schedulerPort.onEntity(new PlayerUuid(player.getUniqueId()), () -> {
                if (!player.isOnline()) {
                    return;
                }
                World world = Bukkit.getWorld(home.worldName());
                if (world == null) {
                    send(player, "navigation.world_unloaded");
                    return;
                }
                Location target = new Location(world, home.x(), home.y(), home.z(), home.yaw(), home.pitch());
                var unused = player.teleportAsync(target);
                send(player, "home.travelled", Placeholder.unparsed("name", home.name()));
            });
        });
    }

    private int executeListHomes(CommandContext<CommandSourceStack> ctx) {
        int allowance = ctx.getSource().getSender() instanceof Player standing
                ? configuration.allowanceFor(standing::hasPermission)
                : 0;
        return withHome(ctx, (player, service, profileId) -> {
            List<Home> homes = service.listHomes(profileId);
            com.uxplima.uxmskyblock.bukkit.menu.HomeList window = homeList.get();
            if (window != null) {
                schedulerPort.onEntity(new PlayerUuid(player.getUniqueId()), () -> {
                    if (player.isOnline() && !window.show(player, homes, allowance)) {
                        listInChat(player, homes, allowance);
                    }
                });
                return;
            }
            listInChat(player, homes, allowance);
        });
    }

    private void listInChat(Player player, List<Home> homes, int allowance) {
        send(
                player,
                "home.list_header",
                Placeholder.unparsed("count", Integer.toString(homes.size())),
                Placeholder.unparsed("max", Integer.toString(allowance)));
        if (homes.isEmpty()) {
            send(player, "home.list_empty");
            return;
        }
        for (Home home : homes) {
            send(
                    player,
                    "home.list_entry",
                    Placeholder.unparsed("name", home.name()),
                    Placeholder.unparsed("world", home.worldName()),
                    Placeholder.unparsed("x", Long.toString(Math.round(home.x()))),
                    Placeholder.unparsed("y", Long.toString(Math.round(home.y()))),
                    Placeholder.unparsed("z", Long.toString(Math.round(home.z()))));
        }
    }

    private int executeDeleteHome(CommandContext<CommandSourceStack> ctx) {
        return withHome(ctx, (player, service, profileId) -> {
            String name = StringArgumentType.getString(ctx, "name");
            if (service.deleteHome(profileId, name)) {
                send(player, "home.deleted", Placeholder.unparsed("name", name));
            } else {
                send(player, "home.unknown", Placeholder.unparsed("name", name));
            }
        });
    }

    private int withHome(CommandContext<CommandSourceStack> ctx, HomeAction action) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            send(ctx.getSource().getSender(), "error.players_only");
            return Cmd.OK;
        }
        HomeService service = homeServiceProvider.get();
        if (service == null || !configuration.enabled()) {
            send(player, "home.disabled");
            return Cmd.OK;
        }
        Optional<ProfileId> optProfile = activeProfile(player);
        if (optProfile.isEmpty()) {
            send(player, "error.session_not_active");
            return Cmd.OK;
        }
        ProfileId profileId = optProfile.get();
        schedulerPort.async(() -> {
            if (player.isOnline()) {
                action.run(player, service, profileId);
            }
        });
        return Cmd.OK;
    }

    @FunctionalInterface
    private interface HomeAction {
        void run(Player player, HomeService service, ProfileId profileId);
    }

    private Optional<ProfileId> activeProfile(Player player) {
        if (sessionCoordinator == null) {
            return Optional.empty();
        }
        return sessionCoordinator.activeProfile(player.getUniqueId());
    }

    private void send(Audience audience, String key, TagResolver... resolvers) {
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
