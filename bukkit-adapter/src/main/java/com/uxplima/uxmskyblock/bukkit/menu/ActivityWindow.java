package com.uxplima.uxmskyblock.bukkit.menu;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.entity.Player;

import com.uxplima.uxmlib.common.Durations;
import com.uxplima.uxmskyblock.bukkit.i18n.DurationText;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityEventType;
import com.uxplima.uxmskyblock.core.domain.activity.ActivityQuery;
import org.jspecify.annotations.Nullable;

public final class ActivityWindow implements org.bukkit.event.Listener {

    private static final Logger LOGGER = Logger.getLogger(ActivityWindow.class.getName());

    public static final String FILE = "island-activity";

    public static final String TOTALS_FILE = "island-activity-totals";

    static final String LINES = "skyblock:activity";

    static final String TOTALS = "skyblock:activity-totals";

    static final String KIND = "skyblock:activity-kind";

    static final String SINCE = "skyblock:activity-since";

    static final String MEMBER = "skyblock:activity-member";

    static final String OPEN_TOTALS = "skyblock:activity-open-totals";

    static final String OPEN_LINES = "skyblock:activity-open-lines";

    public enum View {
        LINES,
        TOTALS
    }

    public record Line(String text, String ago) {
        public Line {
            Objects.requireNonNull(text, "text must not be null");
            Objects.requireNonNull(ago, "ago must not be null");
        }
    }

    public record Total(String player, boolean in, String amount, int lines) {
        public Total {
            Objects.requireNonNull(player, "player must not be null");
            Objects.requireNonNull(amount, "amount must not be null");
        }
    }

    public record Filter(
            @Nullable UUID player,
            Set<ActivityEventType> types,
            String kind,
            @Nullable Duration since,
            String period) {

        static final Filter EVERYTHING = new Filter(null, Set.of(), ALL, null, ALL);

        public static Filter everything() {
            return EVERYTHING;
        }

        public Filter {
            Objects.requireNonNull(types, "types must not be null");
            Objects.requireNonNull(kind, "kind must not be null");
            Objects.requireNonNull(period, "period must not be null");
            types = Set.copyOf(types);
        }

        public ActivityQuery query(String instanceId, Instant now) {
            return new ActivityQuery(instanceId, player, types, since != null ? now.minus(since) : null);
        }
    }

    private static final String ALL = "all";

    private final Messages messages;
    private final Map<UUID, Filter> filters = new ConcurrentHashMap<>();
    private final Map<UUID, List<UUID>> members = new ConcurrentHashMap<>();
    private volatile @Nullable SkyblockMenuEngine engine;
    private volatile BiConsumer<Player, View> reopen = (player, view) -> {};

    public ActivityWindow(Messages messages) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
    }

    public void onChange(BiConsumer<Player, View> reopen) {
        this.reopen = Objects.requireNonNull(reopen, "reopen must not be null");
    }

    public void useMenuEngine(@Nullable SkyblockMenuEngine engine) {
        this.engine = engine;
        if (engine == null) {
            return;
        }
        engine.handedList(LINES);
        engine.handedList(TOTALS);
        engine.action(
                KIND, ctx -> changed(ctx.player(), kind(filterOf(ctx.player().getUniqueId()), ctx.arg()), View.LINES));
        engine.action(
                SINCE,
                ctx -> changed(ctx.player(), since(filterOf(ctx.player().getUniqueId()), ctx.arg()), View.LINES));
        engine.action(MEMBER, ctx -> changed(ctx.player(), member(ctx.player().getUniqueId(), ctx.arg()), View.LINES));
        engine.action(OPEN_TOTALS, ctx -> reopen.accept(ctx.player(), View.TOTALS));
        engine.action(OPEN_LINES, ctx -> reopen.accept(ctx.player(), View.LINES));
    }

    private void changed(Player player, Filter filter, View view) {
        filters.put(player.getUniqueId(), filter);
        reopen.accept(player, view);
    }

    public Filter filterOf(UUID viewer) {
        return filters.getOrDefault(viewer, Filter.EVERYTHING);
    }

    public void forget(UUID viewer) {
        filters.remove(viewer);
        members.remove(viewer);
    }

    @org.bukkit.event.EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        forget(event.getPlayer().getUniqueId());
    }

    static Filter kind(Filter filter, String argument) {
        String written = argument.strip();
        int equals = written.indexOf('=');
        if (written.isEmpty() || written.equalsIgnoreCase(ALL) || equals < 0) {
            return new Filter(filter.player(), Set.of(), ALL, filter.since(), filter.period());
        }
        Set<ActivityEventType> types = EnumSet.noneOf(ActivityEventType.class);
        for (String one : written.substring(equals + 1).split(",", -1)) {
            String name = one.strip().toUpperCase(Locale.ROOT);
            if (name.isEmpty()) {
                continue;
            }
            try {
                types.add(ActivityEventType.valueOf(name));
            } catch (IllegalArgumentException e) {
                LOGGER.log(Level.WARNING, () -> "The feed has no kind of line called " + name + "; it is left out.");
            }
        }
        String name = written.substring(0, equals).strip();
        return new Filter(filter.player(), types, name.isEmpty() ? ALL : name, filter.since(), filter.period());
    }

    static Filter since(Filter filter, String argument) {
        String written = argument.strip();
        if (written.isEmpty() || written.equalsIgnoreCase(ALL)) {
            return new Filter(filter.player(), filter.types(), filter.kind(), null, ALL);
        }
        try {
            Duration stretch = Durations.parse(written);
            if (stretch.isNegative() || stretch.isZero()) {
                throw new IllegalArgumentException("not a stretch of time");
            }
            return new Filter(filter.player(), filter.types(), filter.kind(), stretch, written);
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, () -> "The feed cannot read " + written + " as a stretch of time.");
            return filter;
        }
    }

    Filter member(UUID viewer, String argument) {
        Filter filter = filterOf(viewer);
        List<UUID> known = members.getOrDefault(viewer, List.of());
        if (!argument.strip().equalsIgnoreCase("next") || known.isEmpty()) {
            return new Filter(null, filter.types(), filter.kind(), filter.since(), filter.period());
        }
        int at = filter.player() == null ? -1 : known.indexOf(filter.player());
        UUID next = at + 1 < known.size() ? known.get(at + 1) : null;
        return new Filter(next, filter.types(), filter.kind(), filter.since(), filter.period());
    }

    Map<String, String> filterWords(Player viewer, Function<UUID, String> nameOf) {
        Filter filter = filterOf(viewer.getUniqueId());
        UUID player = filter.player();
        String who = player == null ? messages.words(viewer, "@menu.activity.everyone") : nameOf.apply(player);
        String kind = messages.named(viewer, "menu.activity.kinds", filter.kind(), filter.kind());
        Duration since = filter.since();
        String period = since == null
                ? messages.words(viewer, "@menu.activity.all_time")
                : DurationText.coarse(messages, viewer, since);
        return Map.of("filter_member", who, "filter_kind", kind, "filter_period", period);
    }

    static List<MenuRow> lineRows(List<Line> lines) {
        List<MenuRow> rows = new ArrayList<>(lines.size());
        for (Line line : lines) {
            rows.add(new MenuRow(Map.of("text", line.text(), "ago", line.ago()), line));
        }
        return List.copyOf(rows);
    }

    List<MenuRow> totalRows(Player reader, List<Total> totals) {
        List<MenuRow> rows = new ArrayList<>(totals.size());
        for (Total total : totals) {
            rows.add(new MenuRow(
                    Map.of(
                            "player", total.player(),
                            "way",
                                    messages.words(
                                            reader, total.in() ? "@menu.activity.way_in" : "@menu.activity.way_out"),
                            "amount", total.amount(),
                            "lines", Integer.toString(total.lines()),
                            "material", total.in() ? "LIME_DYE" : "RED_DYE"),
                    total));
        }
        return List.copyOf(rows);
    }

    public boolean showLines(Player player, List<Line> lines, List<UUID> known, Function<UUID, String> nameOf) {
        members.put(player.getUniqueId(), List.copyOf(known));
        Map<String, String> values = new java.util.HashMap<>(filterWords(player, nameOf));
        values.put("count", Integer.toString(lines.size()));
        return open(player, FILE, values, Map.of(LINES, lineRows(lines)));
    }

    public boolean showTotals(Player player, List<Total> totals, Function<UUID, String> nameOf) {
        Map<String, String> values = new java.util.HashMap<>(filterWords(player, nameOf));
        values.put("count", Integer.toString(totals.size()));
        return open(player, TOTALS_FILE, values, Map.of(TOTALS, totalRows(player, totals)));
    }

    private boolean open(Player player, String file, Map<String, String> values, Map<String, List<?>> lists) {
        Objects.requireNonNull(player, "player must not be null");
        SkyblockMenuEngine current = this.engine;
        return current != null && current.open(player, file, values, lists);
    }
}
