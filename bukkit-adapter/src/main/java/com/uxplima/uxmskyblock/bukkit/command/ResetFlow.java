package com.uxplima.uxmskyblock.bukkit.command;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import io.papermc.paper.command.brigadier.CommandSourceStack;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.mojang.brigadier.context.CommandContext;
import com.uxplima.uxmlib.command.Cmd;
import com.uxplima.uxmskyblock.bukkit.i18n.DurationText;
import com.uxplima.uxmskyblock.bukkit.menu.IslandResetConfirmationMenu;
import com.uxplima.uxmskyblock.core.application.antiabuse.IslandAntiAbuseService;
import com.uxplima.uxmskyblock.core.application.recycle.IslandRecycleService;
import com.uxplima.uxmskyblock.core.application.recycle.IslandRecycleService.RecycleResult;
import com.uxplima.uxmskyblock.core.domain.antiabuse.ResetCheckResult;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import org.jspecify.annotations.Nullable;

final class ResetFlow {

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(ResetFlow.class.getName());

    private final IslandLifecycleCommands host;

    ResetFlow(IslandLifecycleCommands host) {
        this.host = host;
    }

    int executeReset(CommandContext<CommandSourceStack> ctx) {
        Audience sender = ctx.getSource().getSender();
        if (!(sender instanceof Player player)) {
            host.send(sender, "error.players_only");
            return Cmd.OK;
        }
        IslandRecycleService recycleService = host.recycleServiceProvider.get();
        if (recycleService == null) {
            host.send(player, "reset.service_disabled");
            return Cmd.OK;
        }

        Optional<ProfileId> optProfile = host.activeProfile(player);
        if (optProfile.isEmpty()) {
            host.send(player, "error.session_not_active");
            return Cmd.OK;
        }

        ProfileId profileId = optProfile.get();
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());
        IslandAntiAbuseService antiAbuse = host.antiAbuseServiceProvider.get();
        boolean bypass = host.mayBypassTheResetRules(player);

        host.schedulerPort.async(() -> {
            if (host.islandLocationService.findIslandId(profileId).isEmpty()) {
                host.send(player, "error.no_island");
                return;
            }
            if (checkResetBlocked(player, antiAbuse, bypass)) {
                return;
            }

            IslandResetConfirmationMenu resetMenu = host.resetMenuProvider.get();
            if (resetMenu == null) {
                host.send(player, "reset.warning");
                host.send(player, "reset.warning_detail");
                host.send(player, "reset.confirm_hint");
                return;
            }
            host.schedulerPort.onEntity(playerUuid, () -> {
                if (player.isOnline()) {
                    resetMenu.open(player, () -> resetConfirmed(player, recycleService));
                }
            });
        });
        return Cmd.OK;
    }

    private boolean checkResetBlocked(Player player, @Nullable IslandAntiAbuseService antiAbuse, boolean bypass) {
        if (antiAbuse == null) {
            return false;
        }
        ResetCheckResult check = antiAbuse.checkResetAllowed(new PlayerUuid(player.getUniqueId()), bypass);
        if (check instanceof ResetCheckResult.CooldownActive cd) {
            host.send(
                    player,
                    "reset.cooldown",
                    Placeholder.unparsed("remaining", DurationText.of(host.messages, player, cd.remaining())));
            return true;
        } else if (check instanceof ResetCheckResult.DailyLimitExceeded dl) {
            host.send(
                    player,
                    "reset.daily_limit",
                    Placeholder.unparsed("max", Integer.toString(dl.maxDailyResets())),
                    Placeholder.unparsed("remaining", DurationText.of(host.messages, player, dl.remaining())));
            return true;
        }
        return false;
    }

    int executeResetConfirm(CommandContext<CommandSourceStack> ctx) {
        Audience sender = ctx.getSource().getSender();
        if (!(sender instanceof Player player)) {
            host.send(sender, "error.players_only");
            return Cmd.OK;
        }
        IslandRecycleService recycleService = host.recycleServiceProvider.get();
        if (recycleService == null) {
            host.send(player, "reset.service_disabled");
            return Cmd.OK;
        }

        resetConfirmed(player, recycleService);
        return Cmd.OK;
    }

    private void resetConfirmed(Player player, IslandRecycleService recycleService) {
        Optional<ProfileId> optProfile = host.activeProfile(player);
        if (optProfile.isEmpty()) {
            host.send(player, "error.session_not_active");
            return;
        }

        ProfileId profileId = optProfile.get();
        IslandAntiAbuseService antiAbuse = host.antiAbuseServiceProvider.get();
        boolean bypass = host.mayBypassTheResetRules(player);

        host.schedulerPort.async(() -> {
            Optional<IslandId> optIsland = host.islandLocationService.findIslandId(profileId);
            if (optIsland.isEmpty()) {
                host.send(player, "error.no_island");
                return;
            }
            IslandId islandId = optIsland.get();
            if (checkResetBlocked(player, antiAbuse, bypass)) {
                return;
            }
            if (antiAbuse != null && !antiAbuse.beginReset(new PlayerUuid(player.getUniqueId()))) {
                host.send(player, "reset.already_running");
                return;
            }
            String code =
                    recycleService.generateResetChallenge(profileId, islandId).code();
            confirmReset(player, recycleService, antiAbuse, profileId, islandId, code);
        });
    }

    private void confirmReset(
            Player player,
            IslandRecycleService recycleService,
            @Nullable IslandAntiAbuseService antiAbuse,
            ProfileId profileId,
            IslandId islandId,
            String code) {
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());
        java.util.List<com.uxplima.uxmskyblock.core.domain.island.IslandMember> others = host.islandLocationService
                .findIsland(islandId)
                .map(island -> island.members().values().stream()
                        .filter(member -> !member.profileId().equals(profileId))
                        .toList())
                .orElse(java.util.List.of());
        CompletableFuture<RecycleResult> erasure;
        try {
            erasure = recycleService.executeReset(profileId, islandId, code, false);
        } catch (RuntimeException e) {
            if (antiAbuse != null) {
                antiAbuse.endReset(playerUuid);
            }
            LOGGER.log(
                    java.util.logging.Level.WARNING,
                    e,
                    () -> "Resetting island " + islandId + " for " + player.getName() + " failed before it started.");
            host.send(player, "reset.failed");
            return;
        }
        var unused = erasure.whenComplete((result, error) -> {
                    if (antiAbuse != null) {
                        antiAbuse.endReset(playerUuid);
                    }
                })
                .thenAccept(result -> {
                    if (result instanceof RecycleResult.Success) {
                        tellTheMembers(others, player.getName());
                    }
                    if (result instanceof RecycleResult.Success && antiAbuse != null) {
                        antiAbuse.recordReset(playerUuid, Instant.now());
                        if (antiAbuse.purgeInventoryOnReset()) {
                            antiAbuse.oweInventoryPurge(playerUuid);
                        }
                    }
                    com.uxplima.uxmskyblock.bukkit.lifecycle.PlayerLifecycle rules = host.lifecycle.get();
                    if (result instanceof RecycleResult.Success && rules != null) {
                        rules.happened(
                                com.uxplima.uxmskyblock.core.domain.lifecycle.LifecycleEvent.RESET,
                                playerUuid,
                                profileId);
                    }
                    host.schedulerPort.onEntity(new PlayerUuid(player.getUniqueId()), () -> {
                        switch (result) {
                            case RecycleResult.Success s -> {
                                host.islandRemoved(islandId);
                                if (antiAbuse != null && antiAbuse.purgeInventoryOnReset()) {
                                    com.uxplima.uxmskyblock.bukkit.antiabuse.ResetInventoryPurge.purgeAndSettle(
                                            antiAbuse, host.schedulerPort, player);
                                }
                                var unusedTeleport =
                                        player.teleportAsync(player.getWorld().getSpawnLocation());
                                host.send(player, "reset.success");
                                host.send(player, "reset.success_hint");
                            }
                            case RecycleResult.NotOwner no -> host.send(player, "reset.not_owner");
                            case RecycleResult.InvalidChallenge ic -> host.send(player, "reset.invalid_challenge");
                            case RecycleResult.IslandNotFound nf -> host.send(player, "reset.island_not_found");
                            case RecycleResult.AlreadyRunning ar -> host.send(player, "reset.already_running");
                            case RecycleResult.Failure f -> {
                                LOGGER.warning(() -> "Resetting island " + islandId + " for " + player.getName()
                                        + " failed: " + f.reason());
                                host.send(player, "reset.failed");
                            }
                        }
                    });
                });
    }

    private void tellTheMembers(
            java.util.List<com.uxplima.uxmskyblock.core.domain.island.IslandMember> members, String owner) {
        for (com.uxplima.uxmskyblock.core.domain.island.IslandMember member : members) {
            Player online = Bukkit.getPlayer(member.playerUuid().value());
            if (online != null) {
                host.send(online, "reset.member_notice", Placeholder.unparsed("player", owner));
                continue;
            }
            var notices = host.notificationService;
            if (notices == null) {
                continue;
            }
            try {
                notices.notify(
                        member.profileId(),
                        com.uxplima.uxmskyblock.core.domain.notification.NotificationCategory.RESET,
                        "notification.island_reset",
                        Map.of("player", owner),
                        null);
            } catch (RuntimeException e) {
                LOGGER.log(
                        java.util.logging.Level.WARNING,
                        e,
                        () -> "Leaving a reset notice for " + member.profileId() + " failed.");
            }
        }
    }
}
