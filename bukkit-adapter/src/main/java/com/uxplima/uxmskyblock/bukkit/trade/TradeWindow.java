package com.uxplima.uxmskyblock.bukkit.trade;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.uxplima.uxmlib.gui.style.MenuTitles;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.runtime.MenuHolder;
import com.uxplima.uxmlib.menu.spec.ContentRegionSpec;
import com.uxplima.uxmlib.menu.spec.MenuSpec;
import com.uxplima.uxmskyblock.bukkit.config.TradeConfiguration;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.menu.SkyblockMenuEngine;
import org.jspecify.annotations.Nullable;

final class TradeWindow {

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(TradeWindow.class.getName());

    static final int ROWS = 6;

    static final int[] MINE = {0, 1, 2, 3, 9, 10, 11, 12, 18, 19, 20, 21, 27, 28, 29, 30, 36, 37, 38, 39};

    static final int[] THEIRS = {5, 6, 7, 8, 14, 15, 16, 17, 23, 24, 25, 26, 32, 33, 34, 35, 41, 42, 43, 44};

    static final int[] DIVIDER = {4, 13, 22, 31, 40, 46, 47, 48, 50, 51, 52};

    static final int READY = 45;

    static final int CANCEL = 49;

    static final int OTHER = 53;

    static final String FILE = "player-trade";

    static final String MINE_REGION = "skyblock:trade-mine";

    static final String THEIRS_REGION = "skyblock:trade-theirs";

    static final String AGREE = "skyblock:trade-agree";

    static final String CALL_OFF = "skyblock:trade-cancel";

    static final String AGREED = "skyblock:trade-agreed";

    static final String THEY_AGREED = "skyblock:trade-they-agreed";

    interface Moves {

        void offer(Player player, Trade trade, int slot, ItemStack item);

        void withdraw(Player player, Trade trade, int index);

        void agree(Player player, Trade trade);

        void callOff(Player player, Trade trade);
    }

    record View(Trade trade, UUID viewer) implements InventoryHolder {
        View {
            Objects.requireNonNull(trade, "trade");
            Objects.requireNonNull(viewer, "viewer");
        }

        @Override
        public Inventory getInventory() {
            throw new UnsupportedOperationException("The holder is a marker; the inventory owns it, not the reverse.");
        }
    }

    private final Messages messages;
    private final TradeConfiguration.Window look;
    private @Nullable SkyblockMenuEngine engine;

    private final java.util.concurrent.atomic.AtomicBoolean saidTheFileCannotHoldATrade =
            new java.util.concurrent.atomic.AtomicBoolean();

    TradeWindow(Messages messages, TradeConfiguration.Window look) {
        this.messages = Objects.requireNonNull(messages, "messages");
        this.look = Objects.requireNonNull(look, "look");
    }

    void useMenuEngine(SkyblockMenuEngine engine, Moves moves) {
        this.engine = Objects.requireNonNull(engine, "engine");
        Objects.requireNonNull(moves, "moves");
        engine.bindings().content(MINE_REGION, new TradeOffers(true, moves));
        engine.bindings().content(THEIRS_REGION, new TradeOffers(false, moves));
        engine.bindings().condition(AGREED, (ctx, args) -> agrees(ctx, true));
        engine.bindings().condition(THEY_AGREED, (ctx, args) -> agrees(ctx, false));
        engine.action(AGREE, ctx -> {
            View view = viewIn(ctx.context());
            if (view != null) {
                moves.agree(ctx.player(), view.trade());
            }
        });
        engine.action(CALL_OFF, ctx -> {
            View view = viewIn(ctx.context());
            if (view != null) {
                moves.callOff(ctx.player(), view.trade());
            }
        });
    }

    private static boolean agrees(MenuContext ctx, boolean viewer) {
        View view = viewIn(ctx);
        if (view == null) {
            return false;
        }
        return view.trade().ready(viewer ? view.viewer() : view.trade().other(view.viewer()));
    }

    static @Nullable View viewIn(MenuContext ctx) {
        return ctx.subjectRaw().orElse(null) instanceof View view ? view : null;
    }

    static @Nullable View viewOf(@Nullable Inventory top) {
        if (top == null) {
            return null;
        }
        if (top.getHolder() instanceof View view) {
            return view;
        }
        return top.getHolder() instanceof MenuHolder menu ? viewIn(menu.ctx()) : null;
    }

    private boolean fileHoldsATrade(SkyblockMenuEngine files) {
        Optional<MenuSpec> spec = files.spec(FILE);
        if (spec.isEmpty()) {
            return false;
        }
        ContentRegionSpec mine = spec.get().contents().get(MINE_REGION);
        ContentRegionSpec theirs = spec.get().contents().get(THEIRS_REGION);
        boolean holds = mine != null
                && theirs != null
                && mine.slots().slots().size() == Trade.MOST_OFFERS
                && theirs.slots().slots().size() == Trade.MOST_OFFERS
                && !mine.editable()
                && !theirs.editable();
        if (!holds && saidTheFileCannotHoldATrade.compareAndSet(false, true)) {
            LOGGER.warning(() -> "menus/" + FILE + ".conf needs the content regions \"" + MINE_REGION + "\" and \""
                    + THEIRS_REGION + "\", " + Trade.MOST_OFFERS + " slots each and not editable. Trades open in"
                    + " the window built in code until it has them.");
        }
        return holds;
    }

    void open(Player viewer, Trade trade, String otherName) {
        SkyblockMenuEngine files = this.engine;
        if (files != null
                && fileHoldsATrade(files)
                && files.openHolding(
                        viewer, FILE, new View(trade, viewer.getUniqueId()), java.util.Map.of("player", otherName))) {
            return;
        }
        Inventory window = Bukkit.createInventory(
                new View(trade, viewer.getUniqueId()),
                ROWS * 9,
                MenuTitles.centre(messages.renderPlain(
                        viewer, "trade.window.title", Placeholder.unparsed("argument_player", otherName))));
        draw(viewer, window, trade);
        viewer.openInventory(window);
    }

    void redraw(Player viewer, Inventory window, Trade trade) {
        SkyblockMenuEngine files = this.engine;
        if (files != null && window.getHolder() instanceof MenuHolder) {
            files.menus().redraw(viewer, FILE);
            return;
        }
        draw(viewer, window, trade);
    }

    void draw(Player viewer, Inventory window, Trade trade) {
        UUID me = viewer.getUniqueId();
        UUID them = trade.other(me);
        fill(window, MINE, trade.offers(me));
        fill(window, THEIRS, trade.offers(them));
        for (int slot : DIVIDER) {
            window.setItem(slot, named(viewer, look.divider(), "trade.window.divider"));
        }
        window.setItem(
                READY,
                trade.ready(me)
                        ? named(viewer, look.ready(), "trade.window.ready")
                        : named(viewer, look.waiting(), "trade.window.waiting"));
        window.setItem(CANCEL, named(viewer, look.cancel(), "trade.window.cancel"));
        window.setItem(
                OTHER,
                trade.ready(them)
                        ? named(viewer, look.otherReady(), "trade.window.other_ready")
                        : named(viewer, look.otherWaiting(), "trade.window.other_waiting"));
    }

    static int mine(int slot) {
        for (int i = 0; i < MINE.length; i++) {
            if (MINE[i] == slot) {
                return i;
            }
        }
        return -1;
    }

    private static void fill(Inventory window, int[] slots, List<Trade.Offer> offers) {
        for (int i = 0; i < slots.length; i++) {
            window.setItem(slots[i], i < offers.size() ? offers.get(i).item() : null);
        }
    }

    private ItemStack named(Player viewer, Material material, String key) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            Component name = messages.renderPlain(viewer, key);
            meta.displayName(name);
            item.setItemMeta(meta);
        }
        return item;
    }
}
