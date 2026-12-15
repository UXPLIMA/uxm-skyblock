package com.uxplima.uxmskyblock.bukkit.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.bukkit.config.BankCurrencySpec;
import com.uxplima.uxmskyblock.bukkit.config.BankMoneySpec;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import org.jspecify.annotations.Nullable;

public final class BankCurrencyList {

    static final String SOURCE = "skyblock:bank-currencies";

    public static final String FILE = "island-bank-currency";

    public static final String BANK_FILE = "island-bank";

    static final String OPEN = "skyblock:bank-currency";

    static final String MOVE = "skyblock:bank-move";

    public static final String HELD = "held_";

    public static final String CARRIED = "carried_";

    public static final String MONEY = "primary";

    static final int QUICK = 2;

    public record Entry(String id, String displayName, String icon, int order, List<Long> quick) {
        public Entry {
            Objects.requireNonNull(id, "id must not be null");
            Objects.requireNonNull(displayName, "displayName must not be null");
            Objects.requireNonNull(icon, "icon must not be null");
            quick = List.copyOf(Objects.requireNonNull(quick, "quick must not be null"));
        }

        public boolean money() {
            return MONEY.equals(id);
        }
    }

    @FunctionalInterface
    public interface Carried {
        Optional<String> of(UUID player, String id);

        static Carried unknown() {
            return (player, id) -> Optional.empty();
        }
    }

    private final Messages messages;
    private final Supplier<BankMoneySpec> money;
    private final Supplier<List<BankCurrencySpec>> currencies;
    private final UnaryOperator<String> typed;
    private volatile Carried carried = Carried.unknown();
    private volatile @Nullable IslandControlMenu control;

    public BankCurrencyList(
            Messages messages,
            Supplier<BankMoneySpec> money,
            Supplier<List<BankCurrencySpec>> currencies,
            UnaryOperator<String> typed) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.money = Objects.requireNonNull(money, "money must not be null");
        this.currencies = Objects.requireNonNull(currencies, "currencies must not be null");
        this.typed = Objects.requireNonNull(typed, "typed must not be null");
    }

    public void useCarried(Carried carried) {
        this.carried = Objects.requireNonNull(carried, "carried must not be null");
    }

    public void useControl(@Nullable IslandControlMenu control) {
        this.control = control;
    }

    public void register(SkyblockMenuEngine engine) {
        Objects.requireNonNull(engine, "engine must not be null");
        engine.bindings().list(SOURCE, ctx -> rows(ctx.viewer(), ctx.arguments()));
        engine.action(
                OPEN,
                ctx -> MenuRow.handle(ctx.context(), Entry.class).ifPresent(entry -> {
                    Map<String, String> values = new HashMap<>(ctx.context().arguments());
                    values.putAll(valuesOf(ctx.player(), entry, ctx.context().arguments()));
                    engine.open(ctx.player(), FILE, values);
                }));
        engine.action(MOVE, ctx -> {
            String currency = ctx.context().arguments().getOrDefault("currency", "");
            lineOf(ctx.arg(), currency).ifPresent(line -> ctx.player().performCommand(typed.apply(line)));
        });
    }

    static Optional<String> lineOf(String written, String currency) {
        String[] words = written.strip().split("\\s+", 2);
        if (words.length < 2 || words[1].isBlank() || currency.isBlank()) {
            return Optional.empty();
        }
        String verb =
                switch (words[0]) {
                    case "in" -> "bank deposit ";
                    case "out" -> "bank withdraw ";
                    default -> "";
                };
        if (verb.isEmpty()) {
            return Optional.empty();
        }
        String amount = words[1].strip();
        return Optional.of(verb + amount + (MONEY.equals(currency) ? "" : " " + currency));
    }

    List<Entry> entries() {
        BankMoneySpec own = money.get();
        List<Entry> entries = new ArrayList<>();
        entries.add(new Entry(MONEY, own.displayName(), own.icon(), own.order(), own.quick()));
        for (BankCurrencySpec spec : currencies.get()) {
            entries.add(new Entry(spec.id(), spec.displayName(), spec.icon(), spec.order(), spec.quick()));
        }
        entries.sort(Comparator.comparingInt(Entry::order)
                .thenComparing(entry -> !entry.money())
                .thenComparing(Entry::id));
        return List.copyOf(entries);
    }

    public Map<String, String> carriedBy(UUID player) {
        Map<String, String> values = new HashMap<>();
        Carried reader = this.carried;
        for (Entry entry : entries()) {
            reader.of(player, entry.id()).ifPresent(amount -> values.put(CARRIED + entry.id(), amount));
        }
        return Map.copyOf(values);
    }

    List<MenuRow> rows(Player viewer, Map<String, String> values) {
        List<MenuRow> rows = new ArrayList<>();
        for (Entry entry : entries()) {
            Map<String, String> own = valuesOf(viewer, entry, values);
            rows.add(new MenuRow(
                    Map.of(
                            "id", entry.id(),
                            "name", own.getOrDefault("currency_name", entry.id()),
                            "amount", own.getOrDefault("currency_amount", "0"),
                            "carried", own.getOrDefault("currency_carried", "?"),
                            "icon", entry.icon()),
                    entry));
        }
        return List.copyOf(rows);
    }

    private Map<String, String> valuesOf(Player viewer, Entry entry, Map<String, String> values) {
        Map<String, String> own = new HashMap<>();
        own.put("currency", entry.id());
        own.put("currency_name", messages.words(viewer, entry.displayName()));
        own.put("currency_icon", entry.icon());
        own.put(
                "currency_amount",
                entry.money() ? values.getOrDefault("balance", "0") : values.getOrDefault(HELD + entry.id(), "0"));
        own.put("currency_carried", values.getOrDefault(CARRIED + entry.id(), "?"));
        List<Long> quick = entry.quick().isEmpty() ? BankCurrencySpec.DEFAULT_QUICK : entry.quick();
        for (int i = 0; i < QUICK; i++) {
            own.put("quick_" + (i + 1), Long.toString(quick.get(Math.min(i, quick.size() - 1))));
        }
        return Map.copyOf(own);
    }

    public void moved(Player player, String currency) {
        IslandControlMenu menu = this.control;
        if (menu == null) {
            return;
        }
        menu.refresh(player, BANK_FILE);
        entries().stream()
                .filter(entry -> entry.id().equals(currency))
                .findFirst()
                .ifPresent(entry -> menu.refresh(player, FILE, values -> {
                    Map<String, String> both = new HashMap<>(values);
                    both.putAll(valuesOf(player, entry, values));
                    return Map.copyOf(both);
                }));
    }
}
