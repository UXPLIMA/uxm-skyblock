package com.uxplima.uxmskyblock.bukkit.command;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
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
import com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator;
import com.uxplima.uxmskyblock.core.application.activity.ActivityFeedService;
import com.uxplima.uxmskyblock.core.application.antiabuse.IslandAntiAbuseService;
import com.uxplima.uxmskyblock.core.application.island.IslandLocationService;
import com.uxplima.uxmskyblock.core.application.membership.IslandMembershipService;
import com.uxplima.uxmskyblock.core.application.notification.NotificationService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.IslandMember;
import com.uxplima.uxmskyblock.core.domain.notification.NotificationCategory;
import org.jspecify.annotations.Nullable;

public final class IslandMembershipCommands {

    private final RemovalVerbs removals = new RemovalVerbs(this);

    final InviteVerbs invites = new InviteVerbs(this);

    private final RoleVerbs roles = new RoleVerbs(this);

    private CommandWindows windows = CommandWindows.none();

    void useWindows(CommandWindows windows) {
        this.windows = java.util.Objects.requireNonNull(windows, "windows must not be null");
    }

    private volatile com.uxplima.uxmskyblock.bukkit.effect.@Nullable InteractionEffects effects;

    private volatile com.uxplima.uxmskyblock.bukkit.effect.@Nullable InteractionEffectPlayer effectPlayer;

    public void useEffects(
            com.uxplima.uxmskyblock.bukkit.effect.@Nullable InteractionEffects effects,
            com.uxplima.uxmskyblock.bukkit.effect.@Nullable InteractionEffectPlayer player) {
        this.effects = effects;
        this.effectPlayer = player;
    }

    void fireMilestone(String interaction, org.bukkit.entity.Player player) {
        com.uxplima.uxmskyblock.bukkit.effect.InteractionEffects written = this.effects;
        com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer plays = this.effectPlayer;
        if (written != null && plays != null) {
            plays.fire(written, interaction, player);
        }
    }

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(IslandMembershipCommands.class.getName());

    private final Supplier<@Nullable IslandMembershipService> membershipServiceProvider;
    final IslandLocationService islandLocationService;
    final SchedulerPort schedulerPort;
    final Messages messages;
    private final @Nullable PlayerSessionCoordinator sessionCoordinator;

    volatile @Nullable IslandAntiAbuseService coopHoppingLock;

    volatile com.uxplima.uxmskyblock.bukkit.config.@Nullable AntiAbuseConfiguration antiAbuseRules;

    private volatile @Nullable NotificationService notificationService;

    final IslandActivityLog activityLog = new IslandActivityLog();

    public IslandMembershipCommands(
            Supplier<@Nullable IslandMembershipService> membershipServiceProvider,
            IslandLocationService islandLocationService,
            SchedulerPort schedulerPort,
            Messages messages,
            @Nullable PlayerSessionCoordinator sessionCoordinator) {
        this.membershipServiceProvider =
                Objects.requireNonNull(membershipServiceProvider, "membershipServiceProvider must not be null");
        this.islandLocationService =
                Objects.requireNonNull(islandLocationService, "islandLocationService must not be null");
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.sessionCoordinator = sessionCoordinator;
    }

    Supplier<com.uxplima.uxmskyblock.bukkit.lifecycle.@Nullable PlayerLifecycle> lifecycle = () -> null;

    public void useLifecycle(Supplier<com.uxplima.uxmskyblock.bukkit.lifecycle.@Nullable PlayerLifecycle> lifecycle) {
        this.lifecycle = java.util.Objects.requireNonNull(lifecycle, "lifecycle must not be null");
    }

    public void useNotifications(@Nullable NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    public void useCoopHoppingLock(
            @Nullable IslandAntiAbuseService lock,
            com.uxplima.uxmskyblock.bukkit.config.@Nullable AntiAbuseConfiguration rules) {
        this.coopHoppingLock = lock;
        this.antiAbuseRules = rules;
    }

    Supplier<com.uxplima.uxmskyblock.core.application.membership.@Nullable IslandRoleShaper> roleShaper = () -> null;

    Supplier<com.uxplima.uxmskyblock.bukkit.config.RoleConfiguration> roleConfiguration =
            com.uxplima.uxmskyblock.bukkit.config.RoleConfiguration::defaults;

    public void useRoleShaper(
            Supplier<com.uxplima.uxmskyblock.core.application.membership.@Nullable IslandRoleShaper> shaper,
            Supplier<com.uxplima.uxmskyblock.bukkit.config.RoleConfiguration> configuration) {
        this.roleShaper = java.util.Objects.requireNonNull(shaper, "shaper must not be null");
        this.roleConfiguration = java.util.Objects.requireNonNull(configuration, "configuration must not be null");
    }

    public void useActivityFeed(@Nullable ActivityFeedService service) {
        this.activityLog.useService(service);
    }

    void tellOrLeave(
            ProfileId recipient,
            String liveKey,
            NotificationCategory category,
            @Nullable String noticeKey,
            Map<String, String> values) {
        Optional<Player> online = onlinePlayerOf(recipient);
        if (online.isPresent()) {
            Player reader = online.get();
            schedulerPort.onEntity(new PlayerUuid(reader.getUniqueId()), () -> {
                if (!reader.isOnline()) {
                    return;
                }
                java.util.List<TagResolver> resolvers = new java.util.ArrayList<>(values.size());
                for (Map.Entry<String, String> value : values.entrySet()) {
                    resolvers.add(Placeholder.unparsed(value.getKey(), messages.words(reader, value.getValue())));
                }
                messages.send(reader, liveKey, resolvers.toArray(new TagResolver[0]));
            });
            return;
        }
        if (noticeKey != null) {
            leaveNotice(recipient, category, noticeKey, values);
        }
    }

    private Optional<Player> onlinePlayerOf(ProfileId profile) {
        PlayerSessionCoordinator sessions = this.sessionCoordinator;
        if (sessions == null) {
            return Optional.empty();
        }
        for (Player online : org.bukkit.Bukkit.getOnlinePlayers()) {
            if (sessions.activeProfile(online.getUniqueId())
                    .filter(profile::equals)
                    .isPresent()) {
                return Optional.of(online);
            }
        }
        return Optional.empty();
    }

    private void leaveNotice(
            ProfileId recipient, NotificationCategory category, String messageKey, Map<String, String> values) {
        NotificationService service = this.notificationService;
        if (service == null) {
            return;
        }
        try {
            service.notify(recipient, category, messageKey, values, null);
        } catch (RuntimeException e) {
            LOGGER.log(
                    java.util.logging.Level.WARNING,
                    e,
                    () -> "Leaving a " + category + " notice for " + recipient + " failed.");
        }
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildInvite() {
        return Cmd.literal("invite")
                .then(Cmd.argument("player", StringArgumentType.word()).executes(invites::executeInvite));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildAccept() {
        return Cmd.literal("accept").executes(invites::executeAccept);
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildDeny() {
        return Cmd.literal("deny").executes(invites::executeDeny);
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildKick() {
        return Cmd.literal("kick")
                .then(Cmd.argument("player", StringArgumentType.word()).executes(removals::executeKick));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildLeave() {
        return Cmd.literal("leave").executes(removals::executeLeave);
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildMembers() {
        return Cmd.literal("members")
                .executes(ctx -> windows.openOr(ctx, "island-members", this::executeMembers))
                .then(Cmd.literal("list").executes(this::executeMembers));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildRole() {
        return Cmd.literal("role")
                .then(Cmd.argument("player", StringArgumentType.word())
                        .executes(roles::executeRoleChoice)
                        .then(Cmd.argument("role", StringArgumentType.word()).executes(roles::executeRole)));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildPermissions() {
        return Cmd.literal("permissions")
                .executes(ctx -> ctx.getSource().getSender() instanceof Player player && windows.openRoles(player)
                        ? Cmd.OK
                        : roles.executePermissionList(ctx))
                .then(Cmd.literal("list").executes(roles::executePermissionList))
                .then(Cmd.literal("create")
                        .then(Cmd.argument("name", StringArgumentType.word()).executes(roles::executeCreateRole)))
                .then(Cmd.literal("delete")
                        .then(Cmd.argument("name", StringArgumentType.word()).executes(this::executeDeleteRole)))
                .then(Cmd.argument("role", StringArgumentType.word())
                        .then(Cmd.argument("permission", StringArgumentType.word())
                                .then(Cmd.argument("state", StringArgumentType.word())
                                        .executes(roles::executeSetPermission))));
    }

    private int executeDeleteRole(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        return roles.withShaper(
                ctx,
                (player, shaper, actor) -> schedulerPort.async(() -> roles.answer(player, shaper.delete(actor, name))));
    }

    @FunctionalInterface
    interface TriConsumer<A, B, C> {
        void accept(A first, B second, C third);
    }

    String permissionsOf(Player reader, com.uxplima.uxmskyblock.core.domain.island.IslandRole role) {
        return role.permissions().stream()
                .map(permission -> messages.named(reader, "permissions", permission.name(), permission.name()))
                .reduce((left, right) -> left + ", " + right)
                .orElse("-");
    }

    private int executeMembers(CommandContext<CommandSourceStack> ctx) {
        return withService(
                ctx,
                (player, service, actor) -> schedulerPort.async(() -> {
                    Optional<IslandId> optIsland = islandLocationService.findIslandId(actor);
                    if (optIsland.isEmpty()) {
                        send(player, "error.no_island");
                        return;
                    }
                    List<IslandMember> members = service.members(optIsland.get());
                    send(player, "member.header", Placeholder.unparsed("count", Integer.toString(members.size())));
                    for (IslandMember member : members) {
                        send(
                                player,
                                "member.entry",
                                Placeholder.unparsed("player", nameOf(member.playerUuid())),
                                Placeholder.unparsed(
                                        "role",
                                        messages.named(
                                                player,
                                                "roles",
                                                member.role().id(),
                                                member.role().displayName())));
                    }
                }));
    }

    @FunctionalInterface
    interface MembershipAction {
        void run(Player player, IslandMembershipService service, ProfileId actor);
    }

    int withService(CommandContext<CommandSourceStack> ctx, MembershipAction action) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            send(ctx.getSource().getSender(), "error.players_only");
            return Cmd.OK;
        }
        IslandMembershipService service = membershipServiceProvider.get();
        if (service == null) {
            send(player, "member.disabled");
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

    Optional<PlayerUuid> resolveUuid(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return Optional.of(new PlayerUuid(online.getUniqueId()));
        }
        @SuppressWarnings("deprecation")
        OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
        if (offline.hasPlayedBefore() || offline.isOnline()) {
            return Optional.of(new PlayerUuid(offline.getUniqueId()));
        }
        return Optional.empty();
    }

    Optional<ProfileId> resolveProfile(String name) {
        if (sessionCoordinator == null) {
            return Optional.empty();
        }
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return sessionCoordinator.activeProfile(online.getUniqueId());
        }
        @SuppressWarnings("deprecation")
        OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
        if (offline.hasPlayedBefore() || offline.isOnline()) {
            return sessionCoordinator.findDurableActiveProfile(offline.getUniqueId());
        }
        return Optional.empty();
    }

    private static String nameOf(PlayerUuid playerUuid) {
        String name = Bukkit.getOfflinePlayer(playerUuid.value()).getName();
        return name == null ? playerUuid.value().toString() : name;
    }

    private Optional<ProfileId> activeProfile(Player player) {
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
