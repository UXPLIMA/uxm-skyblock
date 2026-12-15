package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.util.Map;
import java.util.function.Consumer;

import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.bukkit.menu.IslandControlMenu;
import com.uxplima.uxmskyblock.bukkit.menu.SkyblockMenuEngine;

final class WindowFiles {

    private WindowFiles() {}

    static void connect(GameplayWiring gameplay, SkyblockMenuEngine engine, IslandControlMenu island) {
        if (gameplay.shopMenu() != null) {
            gameplay.shopMenu().useWayBack(island::open);
            gameplay.shopMenu().useMenuEngine(engine);
        }
        if (gameplay.warpBrowseMenu() != null) {
            gameplay.warpBrowseMenu().useMenuEngine(engine);
        }
        if (gameplay.resetConfirmationMenu() != null) {
            gameplay.resetConfirmationMenu().useMenuEngine(engine);
        }
        if (gameplay.boosterMenu() != null) {
            gameplay.boosterMenu().useWayBack(wayBackTo(engine, island, "island-main"));
            gameplay.boosterMenu().useMenuEngine(engine);
        }
        if (gameplay.tradeWiring().enabled()) {
            gameplay.tradeWiring().trades().useMenuEngine(engine);
        }
        if (gameplay.vaultWindow() != null) {
            gameplay.vaultWindow().useMenuEngine(engine);
        }
        if (gameplay.missionsMenu() != null) {
            gameplay.missionsMenu().useWayBack(wayBackTo(engine, island, "island-missions"));
            gameplay.missionsMenu().useMenuEngine(engine);
        }
    }

    private static Consumer<Player> wayBackTo(SkyblockMenuEngine engine, IslandControlMenu island, String menu) {
        return viewer -> {
            if (!engine.open(viewer, menu, Map.of())) {
                island.open(viewer);
            }
        };
    }
}
