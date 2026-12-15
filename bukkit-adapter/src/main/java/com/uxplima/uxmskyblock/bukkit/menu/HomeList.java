package com.uxplima.uxmskyblock.bukkit.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.UnaryOperator;

import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.core.domain.home.Home;
import org.jspecify.annotations.Nullable;

public final class HomeList {

    public static final String FILE = "island-home-list";

    static final String HOMES = "skyblock:homes";

    static final String TRAVEL = "skyblock:home-travel";

    static final String DELETE = "skyblock:home-delete";

    private final UnaryOperator<String> typed;
    private volatile @Nullable SkyblockMenuEngine engine;

    public HomeList(UnaryOperator<String> typed) {
        this.typed = Objects.requireNonNull(typed, "typed must not be null");
    }

    public void useMenuEngine(@Nullable SkyblockMenuEngine engine) {
        this.engine = engine;
        if (engine == null) {
            return;
        }
        engine.handedList(HOMES);
        engine.action(
                TRAVEL,
                ctx -> MenuRow.handle(ctx.context(), Home.class).ifPresent(home -> {
                    ctx.player().closeInventory();
                    ctx.player().performCommand(typed.apply("gohome " + home.name()));
                }));
        engine.action(
                DELETE,
                ctx -> MenuRow.handle(ctx.context(), Home.class).ifPresent(home -> {
                    ctx.player().closeInventory();
                    ctx.player().performCommand(typed.apply("delhome " + home.name()));
                }));
    }

    static List<MenuRow> rows(List<Home> homes) {
        List<MenuRow> rows = new ArrayList<>(homes.size());
        for (Home home : homes) {
            rows.add(new MenuRow(
                    Map.of(
                            "name", home.name(),
                            "world", home.worldName(),
                            "x", Long.toString(Math.round(home.x())),
                            "y", Long.toString(Math.round(home.y())),
                            "z", Long.toString(Math.round(home.z()))),
                    home));
        }
        return List.copyOf(rows);
    }

    public boolean show(Player player, List<Home> homes, int allowance) {
        Objects.requireNonNull(player, "player must not be null");
        Objects.requireNonNull(homes, "homes must not be null");
        SkyblockMenuEngine current = this.engine;
        return current != null
                && current.open(
                        player,
                        FILE,
                        Map.of("count", Integer.toString(homes.size()), "max", Integer.toString(allowance)),
                        Map.of(HOMES, rows(homes)));
    }
}
