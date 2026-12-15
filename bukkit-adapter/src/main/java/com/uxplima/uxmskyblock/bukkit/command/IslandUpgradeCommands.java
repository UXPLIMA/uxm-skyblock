package com.uxplima.uxmskyblock.bukkit.command;

import java.util.List;
import java.util.Locale;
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
import com.uxplima.uxmskyblock.bukkit.i18n.MoneyText;
import com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator;
import com.uxplima.uxmskyblock.core.application.activity.ActivityFeedService;
import com.uxplima.uxmskyblock.core.application.island.IslandLocationService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.application.upgrade.IslandUpgradeService;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityEventType;
import com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.IslandPermission;
import com.uxplima.uxmskyblock.core.domain.session.ServerNodeId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeDefinition;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradePurchaseOutcome;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeTier;
import org.jspecify.annotations.Nullable;

public final class IslandUpgradeCommands {

    private CommandWindows windows = CommandWindows.none();

    void useWindows(CommandWindows windows) {
        this.windows = java.util.Objects.requireNonNull(windows, "windows must not be null");
    }

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(IslandUpgradeCommands.class.getName());

    private volatile com.uxplima.uxmskyblock.bukkit.effect.@Nullable InteractionEffects effects;

    private volatile com.uxplima.uxmskyblock.bukkit.effect.@Nullable InteractionEffectPlayer effectPlayer;

    public void useEffects(
            com.uxplima.uxmskyblock.bukkit.effect.@Nullable InteractionEffects effects,
            com.uxplima.uxmskyblock.bukkit.effect.@Nullable InteractionEffectPlayer player) {
        this.effects = effects;
        this.effectPlayer = player;
    }

    private java.util.function.Consumer<Player> afterPurchase = player -> {};

    public void afterPurchase(java.util.function.Consumer<Player> then) {
        this.afterPurchase = Objects.requireNonNull(then, "then must not be null");
    }

    private void fireMilestone(String interaction, org.bukkit.entity.Player player) {
        com.uxplima.uxmskyblock.bukkit.effect.InteractionEffects written = this.effects;
        com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer plays = this.effectPlayer;
        if (written != null && plays != null) {
            plays.fire(written, interaction, player);
        }
    }

    private final Supplier<@Nullable IslandUpgradeService> upgradeServiceProvider;
    private final IslandLocationService islandLocationService;
    private final SchedulerPort schedulerPort;
    private final ServerNodeId serverNodeId;
    private final Messages messages;

    private final IslandActivityLog activityLog = new IslandActivityLog();

    public void useActivityFeed(@Nullable ActivityFeedService service) {
        this.activityLog.useService(service);
    }

    private final @Nullable PlayerSessionCoordinator sessionCoordinator;

    public IslandUpgradeCommands(
            Supplier<@Nullable IslandUpgradeService> upgradeServiceProvider,
            IslandLocationService islandLocationService,
            SchedulerPort schedulerPort,
            ServerNodeId serverNodeId,
            Messages messages,
            @Nullable PlayerSessionCoordinator sessionCoordinator) {
        this.upgradeServiceProvider =
                Objects.requireNonNull(upgradeServiceProvider, "upgradeServiceProvider must not be null");
        this.islandLocationService =
                Objects.requireNonNull(islandLocationService, "islandLocationService must not be null");
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.serverNodeId = Objects.requireNonNull(serverNodeId, "serverNodeId must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.sessionCoordinator = sessionCoordinator;
    }

    public LiteralArgumentBuilder<CommandSourceStack> build() {
        return buildUnder("upgrades");
    }

    public LiteralArgumentBuilder<CommandSourceStack> buildUnder(String verb) {
        return Cmd.literal(verb)
                .executes(ctx -> windows.openOr(ctx, "island-upgrades", this::executeList))
                .then(Cmd.literal("list").executes(this::executeList))
                .then(Cmd.literal("buy")
                        .then(Cmd.argument("upgrade", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    for (String key : knownKeys()) {
                                        builder.suggest(key);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(this::executeBuy)));
    }

    private List<String> knownKeys() {
        IslandUpgradeService service = upgradeServiceProvider.get();
        if (service == null) {
            return List.of();
        }
        return service.definitions().keySet().stream()
                .map(UpgradeId::key)
                .sorted()
                .toList();
    }

    private int executeList(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            send(ctx.getSource().getSender(), "error.players_only");
            return Cmd.OK;
        }
        IslandUpgradeService service = upgradeServiceProvider.get();
        if (service == null) {
            send(player, "upgrades.disabled");
            return Cmd.OK;
        }
        Optional<ProfileId> optProfile = activeProfile(player);
        if (optProfile.isEmpty()) {
            send(player, "error.session_not_active");
            return Cmd.OK;
        }
        ProfileId profileId = optProfile.get();
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());

        schedulerPort.async(() -> {
            Optional<IslandId> optIsland = islandLocationService.findIslandId(profileId);
            if (optIsland.isEmpty()) {
                schedulerPort.onEntity(playerUuid, () -> send(player, "error.no_island"));
                return;
            }
            IslandId islandId = optIsland.get();
            List<String> lines = describe(service, islandId);
            schedulerPort.onEntity(playerUuid, () -> {
                send(player, "upgrades.header");
                if (lines.isEmpty()) {
                    send(player, "upgrades.none_defined");
                    return;
                }
                for (String line : lines) {
                    sendEntry(player, line);
                }
            });
        });
        return Cmd.OK;
    }

    private List<String> describe(IslandUpgradeService service, IslandId islandId) {
        return service.definitions().values().stream()
                .map(definition -> describeOne(service, islandId, definition))
                .toList();
    }

    private String describeOne(IslandUpgradeService service, IslandId islandId, UpgradeDefinition definition) {
        int tier = definition.effectiveTier(service.getCurrentTier(islandId, definition.id()));
        Optional<UpgradeTier> next = definition.getTier(tier + 1);
        String cost =
                next.map(candidate -> MoneyText.of(candidate.costMinorUnits())).orElse("");
        return definition.id().key().toLowerCase(Locale.ROOT)
                + '\u001f'
                + definition.displayName()
                + '\u001f'
                + tier
                + '\u001f'
                + definition.maxTier()
                + '\u001f'
                + cost;
    }

    private void sendEntry(Player player, String packed) {
        String[] parts = packed.split("\u001f", -1);
        String key = parts[0];
        String name = messages.words(player, parts[1]);
        String tier = parts[2];
        String maxTier = parts[3];
        String cost = parts[4];
        TagResolver[] resolvers = {
            Placeholder.unparsed("key", key),
            Placeholder.unparsed("name", name),
            Placeholder.unparsed("tier", tier),
            Placeholder.unparsed("max_tier", maxTier),
            Placeholder.unparsed("cost", cost)
        };
        send(player, cost.isEmpty() ? "upgrades.entry_maxed" : "upgrades.entry", resolvers);
    }

    private boolean theRoleAllowsIt(IslandId islandId, ProfileId profileId, @Nullable IslandPermission alsoNeeded) {
        return islandLocationService
                .findIsland(islandId)
                .map(island -> {
                    if (island.isOwner(profileId)) {
                        return true;
                    }
                    if (!island.hasPermission(profileId, IslandPermission.BANK_WITHDRAW)) {
                        return false;
                    }
                    return alsoNeeded == null || island.hasPermission(profileId, alsoNeeded);
                })
                .orElse(true);
    }

    private int executeBuy(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getSender() instanceof Player player)) {
            send(ctx.getSource().getSender(), "error.players_only");
            return Cmd.OK;
        }
        IslandUpgradeService service = upgradeServiceProvider.get();
        if (service == null) {
            send(player, "upgrades.disabled");
            return Cmd.OK;
        }
        Optional<ProfileId> optProfile = activeProfile(player);
        if (optProfile.isEmpty()) {
            send(player, "error.session_not_active");
            return Cmd.OK;
        }
        ProfileId profileId = optProfile.get();
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());
        String requested = StringArgumentType.getString(ctx, "upgrade");
        UpgradeId upgradeId = UpgradeId.of(requested);

        if (service.getDefinition(upgradeId).isEmpty()) {
            send(player, "upgrades.unknown", Placeholder.unparsed("key", requested));
            return Cmd.OK;
        }

        schedulerPort.async(() -> {
            Optional<IslandId> optIsland = islandLocationService.findIslandId(profileId);
            if (optIsland.isEmpty()) {
                schedulerPort.onEntity(playerUuid, () -> send(player, "error.no_island"));
                return;
            }
            IslandPermission alsoNeeded = service.getDefinition(upgradeId)
                    .map(UpgradeDefinition::requiredPermission)
                    .orElse(null);
            if (!theRoleAllowsIt(optIsland.get(), profileId, alsoNeeded)) {
                schedulerPort.onEntity(playerUuid, () -> send(player, "upgrades.permission_denied"));
                return;
            }

            UpgradePurchaseOutcome outcome =
                    service.purchaseUpgrade(optIsland.get(), upgradeId, player.getUniqueId(), serverNodeId);
            if (outcome instanceof UpgradePurchaseOutcome.Success bought) {
                activityLog.recordForMembers(
                        optIsland.get(),
                        profileId,
                        ActivityEventType.UPGRADE_PURCHASED,
                        "activity.upgrade_purchased",
                        java.util.Map.of(
                                "player",
                                player.getName(),
                                "key",
                                messages.stored("upgrades.names", upgradeId.key(), upgradeId.key()),
                                "tier",
                                Integer.toString(bought.newTier())));
            }
            String displayName = service.getDefinition(upgradeId)
                    .map(UpgradeDefinition::displayName)
                    .orElse(upgradeId.key());
            schedulerPort.onEntity(playerUuid, () -> report(player, upgradeId, displayName, outcome));
        });
        return Cmd.OK;
    }

    private void report(Player player, UpgradeId upgradeId, String displayName, UpgradePurchaseOutcome outcome) {
        TagResolver name = Placeholder.unparsed("name", messages.words(player, displayName));
        switch (outcome) {
            case UpgradePurchaseOutcome.Success success -> {
                send(
                        player,
                        "upgrades.bought",
                        name,
                        Placeholder.unparsed("key", upgradeId.key()),
                        Placeholder.unparsed("tier", Integer.toString(success.newTier())),
                        Placeholder.unparsed("cost", MoneyText.of(success.costPaid())));
                fireMilestone("upgrade-bought", player);
                afterPurchase.accept(player);
            }
            case UpgradePurchaseOutcome.MaxTierReached maxed ->
                send(
                        player,
                        "upgrades.maxed",
                        name,
                        Placeholder.unparsed("key", upgradeId.key()),
                        Placeholder.unparsed("tier", Integer.toString(maxed.currentTier())));
            case UpgradePurchaseOutcome.InsufficientFunds poor ->
                send(
                        player,
                        "upgrades.too_poor",
                        name,
                        Placeholder.unparsed("key", upgradeId.key()),
                        Placeholder.unparsed("cost", MoneyText.of(poor.requiredAmount())),
                        Placeholder.unparsed("balance", MoneyText.of(poor.availableAmount())));
            case UpgradePurchaseOutcome.UpgradeNotFound notFound ->
                send(
                        player,
                        "upgrades.unknown",
                        Placeholder.unparsed("key", notFound.upgradeId().key()));
            case UpgradePurchaseOutcome.PaymentFailed failed -> {
                LOGGER.info(() -> "Upgrade " + upgradeId.key() + " for " + player.getName() + " was not bought: "
                        + failed.reason());
                send(player, refusalLine(failed));
            }
        }
    }

    static String refusalLine(UpgradePurchaseOutcome.PaymentFailed failed) {
        return switch (failed.kind()) {
            case UNAVAILABLE -> "upgrades.disabled";
            case ELSEWHERE -> "bank.refused_elsewhere";
            case RACED -> "upgrades.raced";
            case BANK_REFUSED -> {
                BankTransactionOutcome bank = failed.bank();
                yield bank == null ? "bank.refused" : BankRefusalLines.keyFor(bank, "bank.refused");
            }
        };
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
