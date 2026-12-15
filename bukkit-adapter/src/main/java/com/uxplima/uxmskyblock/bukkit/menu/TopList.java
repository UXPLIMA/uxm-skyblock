package com.uxplima.uxmskyblock.bukkit.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.UnaryOperator;

import org.bukkit.entity.Player;

import org.jspecify.annotations.Nullable;

public final class TopList {

    public static final String FILE = "island-leaderboard";

    static final String ISLANDS = "skyblock:leaderboard";

    static final String VISIT = "skyblock:top-visit";

    public record Entry(
            int place,
            String name,
            String score,
            @Nullable UUID owner,
            @Nullable String ownerName) {
        public Entry {
            Objects.requireNonNull(name, "name must not be null");
            Objects.requireNonNull(score, "score must not be null");
        }
    }

    private final UnaryOperator<String> typed;
    private volatile @Nullable SkyblockMenuEngine engine;

    public TopList(UnaryOperator<String> typed) {
        this.typed = Objects.requireNonNull(typed, "typed must not be null");
    }

    public void useMenuEngine(@Nullable SkyblockMenuEngine engine) {
        this.engine = engine;
        if (engine == null) {
            return;
        }
        engine.handedList(ISLANDS);
        engine.action(
                VISIT,
                ctx -> MenuRow.handle(ctx.context(), Entry.class)
                        .map(Entry::ownerName)
                        .ifPresent(owner -> {
                            ctx.player().closeInventory();
                            ctx.player().performCommand(typed.apply("visit " + owner));
                        }));
    }

    static List<MenuRow> rows(List<Entry> entries) {
        List<MenuRow> rows = new ArrayList<>(entries.size());
        for (Entry entry : entries) {
            Map<String, String> words = new HashMap<>();
            words.put("place", Integer.toString(entry.place()));
            words.put("name", entry.name());
            words.put("score", entry.score());
            words.put("owner", entry.ownerName() == null ? "?" : entry.ownerName());
            words.put("head", entry.owner() == null ? "PLAYER_HEAD" : "head:" + entry.owner());
            rows.add(new MenuRow(words, entry));
        }
        return List.copyOf(rows);
    }

    public boolean show(Player player, String board, String rank, List<Entry> entries) {
        Objects.requireNonNull(player, "player must not be null");
        Objects.requireNonNull(entries, "entries must not be null");
        SkyblockMenuEngine current = this.engine;
        return current != null
                && current.open(
                        player,
                        FILE,
                        Map.of("board", board, "rank", rank, "count", Integer.toString(entries.size())),
                        Map.of(ISLANDS, rows(entries)));
    }
}
