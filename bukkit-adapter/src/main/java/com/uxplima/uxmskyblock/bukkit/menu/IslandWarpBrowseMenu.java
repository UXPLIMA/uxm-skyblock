package com.uxplima.uxmskyblock.bukkit.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.uxplima.uxmlib.gui.Guis;
import com.uxplima.uxmlib.gui.SimpleGui;
import com.uxplima.uxmlib.gui.item.GuiItem;
import com.uxplima.uxmlib.gui.style.MenuTitles;
import com.uxplima.uxmskyblock.bukkit.bedrock.BedrockFormService;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.warp.IslandWarp;
import org.jspecify.annotations.Nullable;

public final class IslandWarpBrowseMenu {

    public record Entry(IslandWarp warp, String ownerName) {
        public Entry {
            Objects.requireNonNull(warp, "warp must not be null");
            Objects.requireNonNull(ownerName, "ownerName must not be null");
        }
    }

    static final String FILE = "island-warp-directory";

    static final String WARPS = "skyblock:public-warps";

    private final Messages messages;
    private @Nullable BedrockFormService bedrockFormService;
    private volatile @Nullable SkyblockMenuEngine menuEngine;

    private final Map<java.util.UUID, java.util.function.Consumer<Entry>> visits =
            new java.util.concurrent.ConcurrentHashMap<>();

    public IslandWarpBrowseMenu(Messages messages) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
    }

    public void setBedrockFormService(@Nullable BedrockFormService bedrockFormService) {
        this.bedrockFormService = bedrockFormService;
    }

    public void useMenuEngine(@Nullable SkyblockMenuEngine engine) {
        this.menuEngine = engine;
        if (engine == null) {
            return;
        }
        engine.handedList(WARPS);
        engine.action(
                "skyblock:warp-visit",
                ctx -> MenuRow.handle(ctx.context(), Entry.class).ifPresent(entry -> {
                    java.util.function.Consumer<Entry> visit =
                            visits.get(ctx.player().getUniqueId());
                    if (visit != null) {
                        visit.accept(entry);
                    }
                }));
    }

    List<MenuRow> rows(Player player, List<Entry> entries) {
        List<MenuRow> rows = new ArrayList<>(entries.size());
        for (Entry entry : entries) {
            String category = entry.warp().category().name();
            rows.add(new MenuRow(
                    Map.of(
                            "material", iconOf(entry).name(),
                            "name", entry.warp().name().value(),
                            "owner", entry.ownerName(),
                            "category", messages.named(player, "warp.categories", category, category)),
                    entry));
        }
        return List.copyOf(rows);
    }

    public void show(Player player, List<Entry> entries, java.util.function.Consumer<Entry> onVisit) {
        Objects.requireNonNull(player, "player must not be null");
        Objects.requireNonNull(entries, "entries must not be null");
        Objects.requireNonNull(onVisit, "onVisit must not be null");

        BedrockFormService forms = this.bedrockFormService;
        if (forms != null && forms.isBedrock(player)) {
            openForm(forms, player, entries, onVisit);
            return;
        }
        SkyblockMenuEngine engine = this.menuEngine;
        if (engine != null) {
            visits.put(player.getUniqueId(), onVisit);
            if (engine.open(player, FILE, Map.of(), Map.of(WARPS, rows(player, entries)))) {
                return;
            }
        }
        buildGui(player, entries, onVisit).open(player);
    }

    public SimpleGui buildGui(Player player, List<Entry> entries, java.util.function.Consumer<Entry> onVisit) {
        int rows = Math.min(6, Math.max(2, (entries.size() / 9) + 2));
        SimpleGui gui = Guis.gui()
                .title(MenuTitles.centre(messages.renderPlain(player, "menu.warp_browse.title")))
                .rows(rows)
                .build();
        gui.filler().fillRow(rows, GuiItem.display(SkyblockTiles.filler()));

        SkyblockTiles tiles = new SkyblockTiles(messages);
        int slot = 0;
        int lastRowStart = (rows - 1) * 9;
        for (Entry entry : entries) {
            if (slot >= lastRowStart) {
                break;
            }
            gui.set(slot++, GuiItem.button(tile(tiles, player, entry), event -> {
                event.setCancelled(true);
                onVisit.accept(entry);
            }));
        }
        return gui;
    }

    private ItemStack tile(SkyblockTiles tiles, Player player, Entry entry) {
        String category = entry.warp().category().name();
        return tiles.item(
                iconOf(entry),
                player,
                "tile:3 @menu.warp_browse.tile owner kind",
                Placeholder.unparsed("entry_name", entry.warp().name().value()),
                Placeholder.unparsed("entry_owner", entry.ownerName()),
                Placeholder.unparsed("entry_category", messages.named(player, "warp.categories", category, category)));
    }

    private static Material iconOf(Entry entry) {
        Material material = Material.matchMaterial(entry.warp().iconMaterial());
        return material == null || material.isAir() || !material.isItem() ? Material.COMPASS : material;
    }

    private void openForm(
            BedrockFormService forms, Player player, List<Entry> entries, java.util.function.Consumer<Entry> onVisit) {
        List<IslandWarp> warps = new ArrayList<>(entries.size());
        Map<WarpKey, Entry> byWarp = new HashMap<>();
        for (Entry entry : entries) {
            warps.add(entry.warp());
            byWarp.put(keyOf(entry.warp()), entry);
        }
        forms.openWarpDirectoryForm(player, warps, warp -> {
            Entry chosen = byWarp.get(keyOf(warp));
            if (chosen != null) {
                onVisit.accept(chosen);
            }
        });
    }

    private record WarpKey(IslandId islandId, String name) {}

    private static WarpKey keyOf(IslandWarp warp) {
        return new WarpKey(warp.islandId(), warp.name().value());
    }

    public static List<Entry> entriesOf(List<IslandWarp> warps, java.util.function.Function<IslandId, String> owner) {
        Map<IslandId, String> names = new HashMap<>();
        List<Entry> entries = new ArrayList<>(warps.size());
        for (IslandWarp warp : warps) {
            entries.add(new Entry(
                    warp,
                    Optional.ofNullable(names.computeIfAbsent(warp.islandId(), owner))
                            .orElse("?")));
        }
        return entries;
    }
}
