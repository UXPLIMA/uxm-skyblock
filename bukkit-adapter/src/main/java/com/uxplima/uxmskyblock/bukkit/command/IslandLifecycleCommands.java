package com.uxplima.uxmskyblock.bukkit.command;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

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
import com.uxplima.uxmskyblock.bukkit.listener.IslandProtectionListener;
import com.uxplima.uxmskyblock.bukkit.menu.IslandResetConfirmationMenu;
import com.uxplima.uxmskyblock.bukkit.schematic.StarterSchematicEngine;
import com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator;
import com.uxplima.uxmskyblock.bukkit.webmap.IslandMarkerSynchroniser;
import com.uxplima.uxmskyblock.core.application.activity.ActivityFeedService;
import com.uxplima.uxmskyblock.core.application.antiabuse.IslandAntiAbuseService;
import com.uxplima.uxmskyblock.core.application.island.CreateIslandUseCase;
import com.uxplima.uxmskyblock.core.application.island.IslandLocationService;
import com.uxplima.uxmskyblock.core.application.name.IslandNameService;
import com.uxplima.uxmskyblock.core.application.preset.StarterPresetCatalog;
import com.uxplima.uxmskyblock.core.application.recycle.IslandRecycleService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.name.IslandName;
import com.uxplima.uxmskyblock.core.domain.name.IslandNameRefusedException;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import org.jspecify.annotations.Nullable;

public final class IslandLifecycleCommands {

    private final ResetFlow reset = new ResetFlow(this);

    private final CreateFlow create = new CreateFlow(this);

    private volatile com.uxplima.uxmskyblock.bukkit.effect.@Nullable InteractionEffects effects;

    private volatile com.uxplima.uxmskyblock.bukkit.effect.@Nullable InteractionEffectPlayer effectPlayer;

    Supplier<com.uxplima.uxmskyblock.bukkit.lifecycle.@Nullable PlayerLifecycle> lifecycle = () -> null;

    public void useLifecycle(Supplier<com.uxplima.uxmskyblock.bukkit.lifecycle.@Nullable PlayerLifecycle> lifecycle) {
        this.lifecycle = java.util.Objects.requireNonNull(lifecycle, "lifecycle must not be null");
    }

    Supplier<com.uxplima.uxmskyblock.bukkit.config.PresetChoices> presetChoices =
            () -> com.uxplima.uxmskyblock.bukkit.config.PresetChoices.DEFAULT;

    private Supplier<com.uxplima.uxmskyblock.bukkit.menu.@Nullable PresetList> presetList = () -> null;

    java.util.function.Predicate<com.uxplima.uxmskyblock.core.domain.preset.StarterPreset> playableKinds =
            preset -> true;

    public void usePlayableKinds(
            java.util.function.Predicate<com.uxplima.uxmskyblock.core.domain.preset.StarterPreset> playable) {
        this.playableKinds = Objects.requireNonNull(playable, "playable must not be null");
    }

    public void usePresetChoices(
            Supplier<com.uxplima.uxmskyblock.bukkit.config.PresetChoices> choices,
            Supplier<com.uxplima.uxmskyblock.bukkit.menu.@Nullable PresetList> list) {
        this.presetChoices = java.util.Objects.requireNonNull(choices, "choices must not be null");
        this.presetList = java.util.Objects.requireNonNull(list, "list must not be null");
    }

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

    final CreateIslandUseCase createIslandUseCase;
    final IslandLocationService islandLocationService;
    final StarterPresetCatalog presetCatalog;
    final StarterSchematicEngine schematicEngine;
    final IslandProtectionListener protectionListener;
    volatile @Nullable IslandMarkerSynchroniser markerSynchroniser;
    final PlayerSessionCoordinator sessionCoordinator;
    final SchedulerPort schedulerPort;
    final ServerNodeId serverNodeId;
    final String worldName;
    final Supplier<@Nullable IslandAntiAbuseService> antiAbuseServiceProvider;

    private volatile com.uxplima.uxmskyblock.bukkit.config.@Nullable AntiAbuseConfiguration antiAbuseRules;

    final Supplier<@Nullable IslandRecycleService> recycleServiceProvider;
    final Supplier<@Nullable IslandResetConfirmationMenu> resetMenuProvider;
    private final Supplier<@Nullable IslandNameService> nameServiceProvider;
    final Messages messages;

    final IslandActivityLog activityLog = new IslandActivityLog();

    public void useAntiAbuseRules(com.uxplima.uxmskyblock.bukkit.config.@Nullable AntiAbuseConfiguration rules) {
        this.antiAbuseRules = rules;
    }

    public void useActivityFeed(@Nullable ActivityFeedService service) {
        this.activityLog.useService(service);
    }

    volatile com.uxplima.uxmskyblock.core.application.notification.@Nullable NotificationService notificationService;

    public void useNotifications(
            com.uxplima.uxmskyblock.core.application.notification.@Nullable NotificationService service) {
        this.notificationService = service;
    }

    public IslandLifecycleCommands(
            CreateIslandUseCase createIslandUseCase,
            IslandLocationService islandLocationService,
            StarterPresetCatalog presetCatalog,
            StarterSchematicEngine schematicEngine,
            IslandProtectionListener protectionListener,
            PlayerSessionCoordinator sessionCoordinator,
            SchedulerPort schedulerPort,
            ServerNodeId serverNodeId,
            String worldName,
            Supplier<@Nullable IslandAntiAbuseService> antiAbuseServiceProvider,
            Supplier<@Nullable IslandRecycleService> recycleServiceProvider,
            Supplier<@Nullable IslandResetConfirmationMenu> resetMenuProvider,
            Supplier<@Nullable IslandNameService> nameServiceProvider,
            Messages messages) {
        this.createIslandUseCase = Objects.requireNonNull(createIslandUseCase, "createIslandUseCase must not be null");
        this.islandLocationService =
                Objects.requireNonNull(islandLocationService, "islandLocationService must not be null");
        this.presetCatalog = Objects.requireNonNull(presetCatalog, "presetCatalog must not be null");
        this.schematicEngine = Objects.requireNonNull(schematicEngine, "schematicEngine must not be null");
        this.protectionListener = Objects.requireNonNull(protectionListener, "protectionListener must not be null");
        this.sessionCoordinator = Objects.requireNonNull(sessionCoordinator, "sessionCoordinator must not be null");
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.serverNodeId = Objects.requireNonNull(serverNodeId, "serverNodeId must not be null");
        this.worldName = Objects.requireNonNull(worldName, "worldName must not be null");
        this.antiAbuseServiceProvider =
                Objects.requireNonNull(antiAbuseServiceProvider, "antiAbuseServiceProvider must not be null");
        this.recycleServiceProvider =
                Objects.requireNonNull(recycleServiceProvider, "recycleServiceProvider must not be null");
        this.resetMenuProvider = Objects.requireNonNull(resetMenuProvider, "resetMenuProvider must not be null");
        this.nameServiceProvider = Objects.requireNonNull(nameServiceProvider, "nameServiceProvider must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
    }

    public void useMarkerSynchroniser(@Nullable IslandMarkerSynchroniser markerSynchroniser) {
        this.markerSynchroniser = markerSynchroniser;
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildCreate() {
        return Cmd.literal("create")
                .executes(create::executeCreateWithoutKind)
                .then(Cmd.argument("preset", StringArgumentType.word())
                        .executes(ctx -> create.executeCreate(ctx, StringArgumentType.getString(ctx, "preset"))));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildReset() {
        return Cmd.literal("reset")
                .executes(reset::executeReset)
                .then(Cmd.literal("confirm").executes(reset::executeResetConfirm));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildDelete() {
        return Cmd.literal("delete")
                .executes(reset::executeReset)
                .then(Cmd.literal("confirm").executes(reset::executeResetConfirm));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildDisband() {
        return Cmd.literal("disband")
                .executes(reset::executeReset)
                .then(Cmd.literal("confirm").executes(reset::executeResetConfirm));
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildRename() {
        return Cmd.literal("rename")
                .executes(this::executeGetRename)
                .then(Cmd.argument("name", StringArgumentType.greedyString()).executes(this::executeRename));
    }

    String presetName(Player player, com.uxplima.uxmskyblock.core.domain.preset.StarterPreset preset) {
        return messages.words(player, preset.displayName());
    }

    Optional<ProfileId> activeProfile(Player player) {
        if (sessionCoordinator == null) {
            return Optional.empty();
        }
        return sessionCoordinator.activeProfile(player.getUniqueId());
    }

    private Optional<IslandId> findIslandId(Player player) {
        return activeProfile(player).flatMap(islandLocationService::findIslandId);
    }

    void send(Audience audience, String key, TagResolver... resolvers) {
        send(audience, messages.render(audience, key, resolvers));
    }

    void send(Audience audience, Component component) {
        if (audience instanceof Player player) {
            schedulerPort.onEntity(new PlayerUuid(player.getUniqueId()), () -> {
                if (player.isOnline()) {
                    player.sendMessage(component);
                }
            });
        } else {
            audience.sendMessage(component);
        }
    }

    public boolean offerKinds(Player player) {
        com.uxplima.uxmskyblock.bukkit.menu.PresetList list = presetList.get();
        return presetChoices.get().createAsks() && list != null && list.show(player);
    }

    private int executeGetRename(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            send(ctx.getSource().getSender(), "error.players_only");
            return Cmd.OK;
        }
        IslandNameService nameService = nameServiceProvider.get();
        if (nameService == null) {
            send(player, "name.service_disabled");
            return Cmd.OK;
        }
        schedulerPort.async(() -> {
            Optional<IslandId> optIslandId = findIslandId(player);
            if (optIslandId.isEmpty()) {
                send(player, "name.requires_island");
                return;
            }
            Optional<IslandName> current = nameService.getIslandName(optIslandId.get());
            if (current.isPresent()) {
                send(
                        player,
                        "name.current",
                        Placeholder.unparsed("name", current.get().value()));
            } else {
                send(player, "name.unset");
            }
        });
        return Cmd.OK;
    }

    private int executeRename(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            send(ctx.getSource().getSender(), "error.players_only");
            return Cmd.OK;
        }
        IslandNameService nameService = nameServiceProvider.get();
        if (nameService == null) {
            send(player, "name.service_disabled");
            return Cmd.OK;
        }
        Optional<ProfileId> optProfile = activeProfile(player);
        if (optProfile.isEmpty()) {
            send(player, "error.session_not_active");
            return Cmd.OK;
        }
        ProfileId profileId = optProfile.get();
        String rawName = StringArgumentType.getString(ctx, "name");

        schedulerPort.async(() -> {
            Optional<IslandId> optIslandId = findIslandId(player);
            if (optIslandId.isEmpty()) {
                send(player, "name.requires_island");
                return;
            }
            try {
                IslandName newName = nameService.renameIsland(optIslandId.get(), profileId, rawName);
                IslandMarkerSynchroniser markers = this.markerSynchroniser;
                if (markers != null) {
                    markers.onIslandChanged(optIslandId.get());
                }
                send(player, "name.renamed", Placeholder.unparsed("name", newName.value()));
            } catch (IslandNameRefusedException refused) {
                switch (refused.reason()) {
                    case LENGTH ->
                        send(
                                player,
                                "name.refused_length",
                                Placeholder.unparsed("min", Integer.toString(IslandName.MIN_LENGTH)),
                                Placeholder.unparsed("max", Integer.toString(IslandName.MAX_LENGTH)));
                    case CHARACTERS -> send(player, "name.refused_characters");
                    case RESERVED -> send(player, "name.refused_reserved");
                    case UNSAFE -> send(player, "name.refused_unsafe");
                }
            } catch (SecurityException e) {
                send(player, "name.refused_permission");
            } catch (IllegalStateException e) {
                send(player, "name.refused_taken");
            } catch (IllegalArgumentException e) {
                send(player, "name.requires_island");
            }
        });
        return Cmd.OK;
    }

    boolean mayBypassTheResetRules(Player player) {
        com.uxplima.uxmskyblock.bukkit.config.AntiAbuseConfiguration rules = this.antiAbuseRules;
        String node = rules == null
                ? com.uxplima.uxmskyblock.bukkit.config.AntiAbuseConfiguration.DEFAULT_RESET_BYPASS_PERMISSION
                : rules.resetBypassPermission();
        return player.hasPermission(node);
    }

    void islandCreated(IslandId island) {
        IslandMarkerSynchroniser markers = this.markerSynchroniser;
        if (markers != null) {
            markers.onIslandCreated(island);
        }
    }

    void islandRemoved(IslandId island) {
        IslandMarkerSynchroniser markers = this.markerSynchroniser;
        if (markers != null) {
            markers.onIslandRemoved(island);
        }
    }
}
