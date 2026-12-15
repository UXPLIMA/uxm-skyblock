package com.uxplima.uxmskyblock.bukkit.command;

import java.util.Locale;

import org.bukkit.entity.Player;

import io.papermc.paper.command.brigadier.CommandSourceStack;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.mojang.brigadier.context.CommandContext;
import com.uxplima.uxmlib.command.Cmd;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.leaderboard.LeaderboardCategory;
import com.uxplima.uxmskyblock.core.domain.leaderboard.LeaderboardEntry;

final class TopVerbs {

    private final IslandProgressionCommands host;

    TopVerbs(IslandProgressionCommands host) {
        this.host = host;
    }

    int executeTop(CommandContext<CommandSourceStack> ctx, String category) {
        CommandSourceStack src = ctx.getSource();
        String asked = category.trim().toLowerCase(Locale.ROOT);
        com.uxplima.uxmskyblock.api.leaderboard.LeaderboardMetrics registered = host.leaderboards.get();
        com.uxplima.uxmskyblock.api.NamespacedId metricId = com.uxplima.uxmskyblock.api.NamespacedId.of(asked);
        if (registered != null
                && com.uxplima.uxmskyblock.core.application.leaderboard.IslandMetricProviders.categoryOf(metricId)
                        .isEmpty()) {
            var provider = registered.provider(metricId);
            if (provider.isPresent()) {
                return executeMetricTop(src, registered, provider.get());
            }
        }
        LeaderboardCategory cat = com.uxplima.uxmskyblock.core.application.leaderboard.IslandMetricProviders.categoryOf(
                        metricId)
                .orElseGet(() -> switch (asked) {
                    case "worth" -> LeaderboardCategory.WORTH;
                    case "bank" -> LeaderboardCategory.BANK;
                    default -> LeaderboardCategory.LEVEL;
                });

        host.schedulerPort.async(() -> {
            var entries = host.islandLeaderboardService.getTop(cat, 10);
            IslandProgressionCommands.Rank ownRank = rankOf(src.getSender(), cat);
            java.util.Map<IslandId, Component> unnamed = new java.util.HashMap<>();
            for (LeaderboardEntry entry : entries) {
                if (!entry.named()) {
                    unnamed.put(entry.islandId(), host.labels.of(src.getSender(), entry.islandId()));
                }
            }
            com.uxplima.uxmskyblock.bukkit.menu.TopList window = host.topList.get();
            if (window != null && src.getSender() instanceof Player player) {
                java.util.Map<IslandId, java.util.UUID> owners = new java.util.HashMap<>();
                for (LeaderboardEntry entry : entries) {
                    host.islandLocationService
                            .findIsland(entry.islandId())
                            .ifPresent(island -> owners.put(
                                    entry.islandId(), island.ownerPlayerUuid().value()));
                }
                host.schedulerPort.onEntity(new PlayerUuid(player.getUniqueId()), () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    java.util.Map<java.util.UUID, String> ownerNames = new java.util.HashMap<>();
                    owners.values().forEach(owner -> {
                        String name = org.bukkit.Bukkit.getOfflinePlayer(owner).getName();
                        if (name != null) {
                            ownerNames.put(owner, name);
                        }
                    });
                    java.util.List<com.uxplima.uxmskyblock.bukkit.menu.TopList.Entry> shown = entries.stream()
                            .map(entry -> {
                                java.util.UUID owner = owners.get(entry.islandId());
                                return new com.uxplima.uxmskyblock.bukkit.menu.TopList.Entry(
                                        entry.rank(),
                                        IslandProgressionCommands.plain(
                                                IslandProgressionCommands.nameOf(entry, unnamed)),
                                        IslandProgressionCommands.plain(scoreOf(player, cat, entry)),
                                        owner,
                                        owner == null ? null : ownerNames.get(owner));
                            })
                            .toList();
                    String board = IslandProgressionCommands.plain(host.messages.renderPlain(
                            player, "leaderboard.category_" + cat.name().toLowerCase(Locale.ROOT)));
                    if (!window.show(
                            player, board, IslandProgressionCommands.plain(rankWords(player, ownRank)), shown)) {
                        topInChat(src, cat, entries, unnamed, ownRank);
                    }
                });
                return;
            }
            host.schedulerPort.onGlobal(() -> topInChat(src, cat, entries, unnamed, ownRank));
        });

        return Cmd.OK;
    }

    int executeMetricTop(
            CommandSourceStack src,
            com.uxplima.uxmskyblock.api.leaderboard.LeaderboardMetrics registered,
            com.uxplima.uxmskyblock.api.leaderboard.LeaderboardMetricProvider provider) {
        host.schedulerPort.async(() -> {
            var board = registered.ranked(provider.metricId(), 10);
            host.schedulerPort.onGlobal(() -> {
                Audience audience = src.getSender();
                String key = provider.metricId().asString().replace(':', '_');
                String title = host.messages.named(audience, "leaderboard.metrics", key, provider.displayName());
                host.send(audience, "leaderboard.header", Placeholder.unparsed("category", title));
                if (board.isEmpty()) {
                    host.send(audience, "leaderboard.empty");
                    return;
                }
                for (var ranked : board) {
                    host.send(
                            audience,
                            "leaderboard.entry",
                            Placeholder.unparsed("place", Integer.toString(ranked.rank())),
                            Placeholder.unparsed("name", ranked.reading().displayName()),
                            Placeholder.component(
                                    "score",
                                    host.messages.renderPlain(
                                            audience,
                                            "leaderboard.score_value",
                                            Placeholder.unparsed("figure", ranked.formatted()))));
                }
            });
        });
        return Cmd.OK;
    }

    void topInChat(
            CommandSourceStack src,
            LeaderboardCategory cat,
            java.util.List<LeaderboardEntry> entries,
            java.util.Map<IslandId, Component> unnamed,
            IslandProgressionCommands.Rank ownRank) {
        Audience audience = src.getSender();
        Component categoryName = host.messages.renderPlain(
                audience, "leaderboard.category_" + cat.name().toLowerCase(Locale.ROOT));
        host.send(audience, "leaderboard.header", Placeholder.component("category", categoryName));
        if (entries.isEmpty()) {
            host.send(audience, "leaderboard.empty");
        } else {
            for (LeaderboardEntry entry : entries) {
                host.send(
                        audience,
                        "leaderboard.entry",
                        Placeholder.unparsed("place", Integer.toString(entry.rank())),
                        Placeholder.component("name", IslandProgressionCommands.nameOf(entry, unnamed)),
                        Placeholder.component("score", scoreOf(audience, cat, entry)));
            }
        }
        if (ownRank == IslandProgressionCommands.Rank.NOT_PLACED) {
            host.send(audience, "leaderboard.your_rank_unplaced");
        } else if (ownRank.place() > 0) {
            host.send(
                    audience,
                    "leaderboard.your_rank",
                    Placeholder.unparsed("place", Integer.toString(ownRank.place())));
        }
    }

    Component scoreOf(Audience reader, LeaderboardCategory cat, LeaderboardEntry entry) {
        return cat == LeaderboardCategory.LEVEL
                ? host.messages.renderPlain(
                        reader,
                        "leaderboard.score_level",
                        Placeholder.unparsed("island_level", Long.toString(entry.score())))
                : host.messages.renderPlain(
                        reader,
                        "leaderboard.score_money",
                        Placeholder.unparsed(
                                "amount", com.uxplima.uxmskyblock.bukkit.i18n.MoneyText.of(entry.score())));
    }

    Component rankWords(Audience reader, IslandProgressionCommands.Rank rank) {
        if (rank == IslandProgressionCommands.Rank.NOT_PLACED) {
            return host.messages.renderPlain(reader, "menu.leaderboard.rank_unplaced");
        }
        if (rank.place() > 0) {
            return host.messages.renderPlain(
                    reader,
                    "menu.leaderboard.rank_placed",
                    Placeholder.unparsed("place", Integer.toString(rank.place())));
        }
        return host.messages.renderPlain(reader, "menu.leaderboard.rank_none");
    }

    IslandProgressionCommands.Rank rankOf(Audience sender, LeaderboardCategory category) {
        if (!(sender instanceof Player player)) {
            return IslandProgressionCommands.Rank.NOTHING_TO_SAY;
        }
        return host.activeProfile(player)
                .flatMap(host.islandLocationService::findIslandId)
                .map(islandId -> {
                    java.util.OptionalInt place = host.islandLeaderboardService.getRank(category, islandId);
                    return place.isPresent()
                            ? new IslandProgressionCommands.Rank(place.getAsInt())
                            : IslandProgressionCommands.Rank.NOT_PLACED;
                })
                .orElse(IslandProgressionCommands.Rank.NOTHING_TO_SAY);
    }
}
