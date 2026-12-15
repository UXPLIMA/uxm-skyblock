package com.uxplima.uxmskyblock.bukkit.tradewinds;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.uxplima.uxmlib.gui.Guis;
import com.uxplima.uxmlib.gui.SimpleGui;
import com.uxplima.uxmlib.gui.item.GuiItem;
import com.uxplima.uxmlib.gui.style.MenuTitles;
import com.uxplima.uxmskyblock.bukkit.bedrock.BedrockFormService;
import com.uxplima.uxmskyblock.bukkit.config.TradeWindsConfiguration;
import com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer;
import com.uxplima.uxmskyblock.bukkit.effect.InteractionEffects;
import com.uxplima.uxmskyblock.bukkit.i18n.DurationText;
import com.uxplima.uxmskyblock.bukkit.i18n.ItemNames;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.i18n.MoneyText;
import com.uxplima.uxmskyblock.bukkit.menu.MenuRow;
import com.uxplima.uxmskyblock.bukkit.menu.SkyblockMenuEngine;
import com.uxplima.uxmskyblock.bukkit.menu.SkyblockTiles;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.application.tradewinds.Port;
import com.uxplima.uxmskyblock.core.application.tradewinds.PortMarket;
import com.uxplima.uxmskyblock.core.application.tradewinds.Ranks;
import com.uxplima.uxmskyblock.core.application.tradewinds.VesselsPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.island.IslandPermission;
import com.uxplima.uxmskyblock.core.domain.result.Result;
import org.jspecify.annotations.Nullable;

public final class Harbour {

    private final HarbourMarket marketWindow = new HarbourMarket(this);

    private static final Logger LOGGER = Logger.getLogger(Harbour.class.getName());

    final PortMarket market;
    final TradeWindsConfiguration config;
    final VesselsPort holds;
    final PortMarket.Goods goods;
    final Crew crew;
    private final SchedulerPort scheduler;
    final Messages messages;
    private final Clock clock;

    @Nullable BedrockFormService forms;

    volatile @Nullable SkyblockMenuEngine menuEngine;
    private volatile @Nullable InteractionEffectPlayer effectPlayer;
    private volatile InteractionEffects effects = InteractionEffects.none();
    private volatile @Nullable SeaWatch sea;

    static final String SAIL_FILE = "tradewinds-sail";

    static final String PORTS = "tradewinds:ports";

    static final String MARKET_FILE = "tradewinds-market";

    static final String GOODS = "tradewinds:goods";

    record Choice(Port port, Port.Good good) {}

    @SuppressWarnings("TooManyParameters")
    public Harbour(
            PortMarket market,
            TradeWindsConfiguration config,
            VesselsPort holds,
            PortMarket.Goods goods,
            Crew crew,
            SchedulerPort scheduler,
            Messages messages,
            Clock clock) {
        this.market = Objects.requireNonNull(market, "market");
        this.config = Objects.requireNonNull(config, "config");
        this.holds = Objects.requireNonNull(holds, "holds");
        this.goods = Objects.requireNonNull(goods, "goods");
        this.crew = Objects.requireNonNull(crew, "crew");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void useEffects(InteractionEffectPlayer player, InteractionEffects written) {
        this.effects = Objects.requireNonNull(written, "written");
        this.effectPlayer = Objects.requireNonNull(player, "player");
    }

    public void useMenuEngine(@Nullable SkyblockMenuEngine engine) {
        this.menuEngine = engine;
        if (engine == null) {
            return;
        }
        engine.handedList(PORTS);
        engine.handedList(GOODS);
        engine.action(
                "tradewinds:set-sail",
                ctx -> MenuRow.handle(ctx.context(), Port.class)
                        .ifPresent(port -> vesselOf(ctx.context()).ifPresent(vessel -> {
                            ctx.player().closeInventory();
                            setSail(ctx.player(), vessel, port);
                        })));
        engine.action("tradewinds:buy", ctx -> tradeFromFile(ctx, true));
        engine.action("tradewinds:sell", ctx -> tradeFromFile(ctx, false));
    }

    private void tradeFromFile(com.uxplima.uxmlib.menu.runtime.MenuActionContext ctx, boolean buying) {
        MenuRow.handle(ctx.context(), Choice.class)
                .filter(choice -> buying ? choice.good().sold() : choice.good().bought())
                .ifPresent(choice -> vesselOf(ctx.context())
                        .ifPresent(vessel ->
                                marketWindow.trade(ctx.player(), vessel, choice.port(), choice.good(), buying)));
    }

    private static Optional<IslandId> vesselOf(com.uxplima.uxmlib.menu.runtime.MenuContext ctx) {
        String vessel = ctx.arguments().getOrDefault("vessel", "");
        return vessel.isEmpty() ? Optional.empty() : Optional.of(IslandId.of(java.util.UUID.fromString(vessel)));
    }

    String portWord(Player player, Port port) {
        String key = "tradewinds.ports." + port.id();
        return messages.raw(player, key) == null ? port.id() : "<key:" + key + ">";
    }

    List<MenuRow> portRows(Player player, PortMarket.Where where) {
        List<MenuRow> rows = new ArrayList<>();
        for (Port port : config.ports()) {
            String state = state(port, where);
            rows.add(new MenuRow(
                    Map.of(
                            "material", material(config.icon(port)).name(),
                            "port", portWord(player, port),
                            "time", DurationText.of(messages, player, Duration.ofSeconds(port.voyageSeconds())),
                            "left", time(player, arrivesAt(where)),
                            "where", "<key:" + state + ">",
                            "facts", "voyage state:where" + ("tradewinds.sail.here".equals(state) ? " -action" : "")),
                    port));
        }
        return List.copyOf(rows);
    }

    static List<MenuRow> goodRows(Stall stall) {
        List<MenuRow> rows = new ArrayList<>();
        for (Offer offer : stall.offers()) {
            rows.add(new MenuRow(
                    Map.of(
                            "material", material(offer.good().item()).name(),
                            "item", ItemNames.word(offer.good().item()),
                            "lot", Integer.toString(offer.good().lot()),
                            "buy", MoneyText.of(offer.asks() * offer.good().lot()),
                            "sell", MoneyText.of(offer.pays() * offer.good().lot()),
                            "held", Integer.toString(offer.held()),
                            "demand", Long.toString(offer.demand()),
                            "facts", factsOf(offer)),
                    new Choice(stall.port(), offer.good())));
        }
        return List.copyOf(rows);
    }

    static String factsOf(Offer offer) {
        boolean sold = offer.good().sold();
        boolean bought = offer.good().bought();
        StringBuilder facts = new StringBuilder();
        if (sold) {
            facts.append("buy ");
        }
        if (bought) {
            facts.append("sell ");
        }
        if (offer.demand() > 0) {
            facts.append("demand ");
        }
        facts.append("held");
        if (sold != bought) {
            facts.append(
                    sold ? " action:@tradewinds.market.good.buy_only" : " action:@tradewinds.market.good.sell_only");
        } else if (!sold) {
            facts.append(" -action");
        }
        return facts.toString();
    }

    public void useSea(@Nullable SeaWatch watch) {
        this.sea = watch;
    }

    public void useForms(@Nullable BedrockFormService forms) {
        this.forms = forms;
    }

    public void sail(Player player) {
        Result<IslandId, String> aboard = crew.aboard(player);
        if (!aboard.isOk()) {
            messages.send(player, aboard.errorOrThrow());
            return;
        }
        IslandId vessel = aboard.orElseThrow();
        if (config.ports().isEmpty()) {
            messages.send(player, "tradewinds.sail.no_ports");
            return;
        }
        off(player, () -> market.where(vessel), where -> openSail(player, vessel, where));
    }

    public void market(Player player) {
        Result<IslandId, String> aboard = crew.aboard(player, IslandPermission.SHOP_ACCESS);
        if (!aboard.isOk()) {
            messages.send(player, aboard.errorOrThrow());
            return;
        }
        IslandId vessel = aboard.orElseThrow();
        off(player, () -> marketWindow.stall(vessel), found -> {
            if (!found.isOk()) {
                messages.send(player, found.errorOrThrow());
                return;
            }
            marketWindow.openMarket(player, vessel, found.orElseThrow());
        });
    }

    record Trade(Result<PortMarket.Deal, String> made, Ranks.Rank before, Ranks.Rank after) {}

    record Offer(Port.Good good, long pays, long asks, int held, long demand) {}

    record Stall(Port port, List<Offer> offers) {}

    private void openSail(Player player, IslandId vessel, PortMarket.Where where) {
        BedrockFormService bedrock = forms;
        if (bedrock != null && bedrock.isBedrock(player)) {
            List<BedrockFormService.Choice> choices = new ArrayList<>();
            for (Port port : config.ports()) {
                choices.add(new BedrockFormService.Choice(
                        legacy(messages.renderPlain(
                                player, "tradewinds.sail.form_entry", portTags(player, port, where))),
                        () -> onThread(player, () -> setSail(player, vessel, port))));
            }
            bedrock.openChoiceForm(player, "tradewinds.sail.title", "tradewinds.sail.form_body", choices);
            return;
        }
        SkyblockMenuEngine engine = this.menuEngine;
        if (engine != null
                && engine.open(
                        player,
                        SAIL_FILE,
                        Map.of("vessel", vessel.value().toString()),
                        Map.of(PORTS, portRows(player, where)))) {
            return;
        }
        int rows = Math.min(6, Math.max(1, (config.ports().size() + 8) / 9));
        SimpleGui gui = Guis.gui()
                .title(MenuTitles.centre(messages.renderPlain(player, "tradewinds.sail.title")))
                .rows(rows)
                .build();
        SkyblockTiles tiles = new SkyblockTiles(messages);
        int slot = 0;
        for (Port port : config.ports()) {
            if (slot >= rows * 9) {
                break;
            }
            String state = state(port, where);
            TagResolver[] tags = withTag(
                    portTags(player, port, where),
                    Placeholder.component(
                            "entry_where", messages.renderPlain(player, state, portTags(player, port, where))));
            String line = "tile:3 @tradewinds.sail.port voyage state:where"
                    + ("tradewinds.sail.here".equals(state) ? " -action" : "");
            gui.set(slot++, GuiItem.button(tiles.item(material(config.icon(port)), player, line, tags), event -> {
                event.setCancelled(true);
                player.closeInventory();
                setSail(player, vessel, port);
            }));
        }
        gui.open(player);
    }

    void setSail(Player player, IslandId vessel, Port port) {
        Result<IslandId, String> still = crew.aboard(player, vessel, IslandPermission.SETTINGS_MODIFY);
        if (!still.isOk()) {
            messages.send(player, still.errorOrThrow());
            return;
        }
        off(
                player,
                () -> {
                    Instant setOut = clock.instant();
                    Result<Instant, String> sailing = market.sail(vessel, port);
                    SeaWatch watch = sea;
                    if (sailing.isOk() && watch != null) {
                        watch.sailed(vessel, port.id(), setOut, sailing.orElseThrow());
                    }
                    return sailing;
                },
                sailed -> {
                    if (!sailed.isOk()) {
                        messages.send(player, sailed.errorOrThrow(), name(player, port));
                        return;
                    }
                    Instant arrives = sailed.orElseThrow();
                    messages.send(
                            player,
                            "tradewinds.sail.sailed",
                            name(player, port),
                            Placeholder.unparsed("time", time(player, arrives)));
                    InteractionEffectPlayer fires = effectPlayer;
                    if (fires != null) {
                        fires.fire(
                                effects,
                                "vessel-sailed",
                                player,
                                Map.of(
                                        "port",
                                        port.id(),
                                        "seconds",
                                        Long.toString(Math.max(
                                                0,
                                                Duration.between(clock.instant(), arrives)
                                                        .toSeconds()))));
                    }
                });
    }

    private static TagResolver[] withTag(TagResolver[] tags, TagResolver more) {
        TagResolver[] all = java.util.Arrays.copyOf(tags, tags.length + 1);
        all[tags.length] = more;
        return all;
    }

    void onThread(Player player, Runnable work) {
        scheduler.onEntity(PlayerUuid.of(player.getUniqueId()), work);
    }

    <T> void off(Player player, java.util.function.Supplier<T> work, java.util.function.Consumer<T> then) {
        PlayerUuid who = PlayerUuid.of(player.getUniqueId());
        scheduler.async(() -> {
            T answer;
            try {
                answer = work.get();
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, "A TradeWinds voyage or trade of " + who + " failed", e);
                scheduler.onEntity(who, () -> messages.send(player, "tradewinds.market.busy"));
                return;
            }
            scheduler.onEntity(who, () -> then.accept(answer));
        });
    }

    private TagResolver[] portTags(Player player, Port port, PortMarket.Where where) {
        String voyage = DurationText.of(messages, player, Duration.ofSeconds(port.voyageSeconds()));
        String left = time(player, arrivesAt(where));
        return new TagResolver[] {
            name(player, port),
            Placeholder.unparsed("time", voyage),
            Placeholder.unparsed("left", left),
            Names.of(messages, player, "entry_port", "ports", port.id()),
            Placeholder.unparsed("entry_time", voyage),
            Placeholder.unparsed("entry_left", left)
        };
    }

    private Instant arrivesAt(PortMarket.Where where) {
        return where instanceof PortMarket.Where.Sailing sailing ? sailing.arrivesAt() : clock.instant();
    }

    private static String state(Port port, PortMarket.Where where) {
        return switch (where) {
            case PortMarket.Where.Docked docked when docked.portId().equals(port.id()) -> "tradewinds.sail.here";
            case PortMarket.Where.Sailing sailing when sailing.portId().equals(port.id()) -> "tradewinds.sail.bound";
            default -> "tradewinds.sail.away";
        };
    }

    static TagResolver[] offerTags(Offer offer) {
        String lot = Integer.toString(offer.good().lot());
        String buy = MoneyText.of(offer.asks() * offer.good().lot());
        String sell = MoneyText.of(offer.pays() * offer.good().lot());
        String held = Integer.toString(offer.held());
        String demand = Long.toString(offer.demand());
        return new TagResolver[] {
            ItemNames.placeholder("item", offer.good().item()),
            Placeholder.unparsed("lot", lot),
            Placeholder.unparsed("buy", buy),
            Placeholder.unparsed("sell", sell),
            Placeholder.unparsed("held", held),
            ItemNames.placeholder("entry_item", offer.good().item()),
            Placeholder.unparsed("entry_lot", lot),
            Placeholder.unparsed("entry_buy", buy),
            Placeholder.unparsed("entry_sell", sell),
            Placeholder.unparsed("entry_held", held),
            Placeholder.unparsed("entry_demand", demand)
        };
    }

    private TagResolver name(Player player, Port port) {
        return Names.of(messages, player, "port", "ports", port.id());
    }

    private String time(Player player, Instant until) {
        Duration left = Duration.between(clock.instant(), until);
        return DurationText.of(messages, player, left.isNegative() ? Duration.ZERO : left);
    }

    static Material material(String name) {
        Material material = Material.matchMaterial(name);
        return material == null || material.isAir() ? Material.OAK_BOAT : material;
    }

    static String legacy(Component line) {
        return com.uxplima.uxmskyblock.bukkit.bedrock.FormText.of(line);
    }

    void trade(Player player, IslandId vessel, Port port, Port.Good good, boolean buying) {
        marketWindow.trade(player, vessel, port, good, buying);
    }
}
