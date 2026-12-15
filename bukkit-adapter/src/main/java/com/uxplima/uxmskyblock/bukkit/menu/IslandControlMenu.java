package com.uxplima.uxmskyblock.bukkit.menu;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.uxplima.uxmlib.gui.Guis;
import com.uxplima.uxmlib.gui.SimpleGui;
import com.uxplima.uxmlib.gui.item.GuiItem;
import com.uxplima.uxmlib.gui.style.MenuTitles;
import com.uxplima.uxmskyblock.bukkit.bedrock.BedrockFormService;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator;
import com.uxplima.uxmskyblock.core.application.bank.IslandBankPort;
import com.uxplima.uxmskyblock.core.application.island.IslandLocationService;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.application.upgrade.IslandUpgradeStoragePort;
import com.uxplima.uxmskyblock.core.domain.bank.IslandBank;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;
import com.uxplima.uxmskyblock.core.domain.island.IslandLocation;
import com.uxplima.uxmskyblock.core.domain.upgrade.UpgradeId;
import org.jspecify.annotations.Nullable;

public final class IslandControlMenu {

    private final ControlMenuDrawing drawing = new ControlMenuDrawing(this);

    final IslandStoragePort islandStoragePort;
    final IslandBankPort islandBankPort;
    final IslandUpgradeStoragePort upgradeStoragePort;
    final IslandLocationService locationService;
    final SchedulerPort schedulerPort;
    final String worldName;
    final Function<UUID, Optional<ProfileId>> activeProfileProvider;
    final @Nullable BedrockFormService bedrockFormService;
    volatile @Nullable SkyblockMenuEngine menuEngine;

    volatile @Nullable ToIntFunction<IslandId> vaultPages;
    volatile @Nullable UnaryOperator<Map<UpgradeId, Integer>> upgradeStanding;
    volatile @Nullable UpgradeWords upgradeWords;
    final Messages messages;

    public IslandControlMenu(
            IslandStoragePort islandStoragePort,
            IslandBankPort islandBankPort,
            IslandUpgradeStoragePort upgradeStoragePort,
            IslandLocationService locationService,
            SchedulerPort schedulerPort,
            String worldName,
            Function<UUID, Optional<ProfileId>> activeProfileProvider,
            @Nullable BedrockFormService bedrockFormService,
            Messages messages) {
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.islandStoragePort = Objects.requireNonNull(islandStoragePort, "islandStoragePort must not be null");
        this.islandBankPort = Objects.requireNonNull(islandBankPort, "islandBankPort must not be null");
        this.upgradeStoragePort = Objects.requireNonNull(upgradeStoragePort, "upgradeStoragePort must not be null");
        this.locationService = Objects.requireNonNull(locationService, "locationService must not be null");
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.worldName = Objects.requireNonNull(worldName, "worldName must not be null");
        this.activeProfileProvider =
                Objects.requireNonNull(activeProfileProvider, "activeProfileProvider must not be null");
        this.bedrockFormService = bedrockFormService;
    }

    public IslandControlMenu(
            IslandStoragePort islandStoragePort,
            IslandBankPort islandBankPort,
            IslandUpgradeStoragePort upgradeStoragePort,
            IslandLocationService locationService,
            SchedulerPort schedulerPort,
            String worldName,
            Function<UUID, Optional<ProfileId>> activeProfileProvider,
            Messages messages) {
        this(
                islandStoragePort,
                islandBankPort,
                upgradeStoragePort,
                locationService,
                schedulerPort,
                worldName,
                activeProfileProvider,
                null,
                messages);
    }

    public IslandControlMenu(
            IslandStoragePort islandStoragePort,
            IslandBankPort islandBankPort,
            IslandUpgradeStoragePort upgradeStoragePort,
            IslandLocationService locationService,
            SchedulerPort schedulerPort,
            String worldName,
            @Nullable PlayerSessionCoordinator sessionCoordinator,
            @Nullable BedrockFormService bedrockFormService,
            Messages messages) {
        this(
                islandStoragePort,
                islandBankPort,
                upgradeStoragePort,
                locationService,
                schedulerPort,
                worldName,
                sessionCoordinator != null ? sessionCoordinator::activeProfile : uuid -> Optional.empty(),
                bedrockFormService,
                messages);
    }

    public IslandControlMenu(
            IslandStoragePort islandStoragePort,
            IslandBankPort islandBankPort,
            IslandUpgradeStoragePort upgradeStoragePort,
            IslandLocationService locationService,
            SchedulerPort schedulerPort,
            String worldName,
            @Nullable PlayerSessionCoordinator sessionCoordinator,
            Messages messages) {
        this(
                islandStoragePort,
                islandBankPort,
                upgradeStoragePort,
                locationService,
                schedulerPort,
                worldName,
                sessionCoordinator,
                null,
                messages);
    }

    public IslandControlMenu(
            IslandStoragePort islandStoragePort,
            IslandBankPort islandBankPort,
            IslandUpgradeStoragePort upgradeStoragePort,
            IslandLocationService locationService,
            SchedulerPort schedulerPort,
            String worldName,
            Messages messages) {
        this(
                islandStoragePort,
                islandBankPort,
                upgradeStoragePort,
                locationService,
                schedulerPort,
                worldName,
                (PlayerSessionCoordinator) null,
                messages);
    }

    public void useMenuEngine(@Nullable SkyblockMenuEngine menuEngine) {
        this.menuEngine = menuEngine;
    }

    public void useVaultPages(@Nullable ToIntFunction<IslandId> vaultPages) {
        this.vaultPages = vaultPages;
    }

    public void useUpgradeStanding(@Nullable UnaryOperator<Map<UpgradeId, Integer>> standing) {
        this.upgradeStanding = standing;
    }

    public void useUpgradeWords(@Nullable UpgradeWords upgradeWords) {
        this.upgradeWords = upgradeWords;
    }

    static Map<String, String> withCarried(Map<String, String> values, Map<String, String> carrying) {
        if (carrying.isEmpty()) {
            return values;
        }
        Map<String, String> both = new HashMap<>(values);
        both.putAll(carrying);
        return Map.copyOf(both);
    }

    static Map<String, String> numbers(
            Island island, @Nullable IslandBank bank, @Nullable Map<UpgradeId, Integer> upgrades, int vaultPages) {
        long minorBalance = bank != null ? bank.primaryBalanceMinorUnits() : 0L;
        Map<UpgradeId, Integer> tiers = upgrades != null ? upgrades : Map.of();
        IslandBounds bounds = island.bounds();
        return Map.ofEntries(
                Map.entry("island", island.id().value().toString()),
                Map.entry("balance", com.uxplima.uxmskyblock.bukkit.i18n.MoneyText.of(minorBalance)),
                Map.entry("crystals", String.valueOf(bank != null ? bank.crystalsBalance() : 0L)),
                Map.entry("exp", String.valueOf(bank != null ? bank.expBalance() : 0L)),
                Map.entry("member_count", String.valueOf(island.members().size())),
                Map.entry("radius", String.valueOf(bounds.radius())),
                Map.entry("center_x", String.valueOf(bounds.centerX())),
                Map.entry("center_z", String.valueOf(bounds.centerZ())),
                Map.entry("size_tier", String.valueOf(tiers.getOrDefault(UpgradeId.SIZE, 0))),
                Map.entry("members_tier", String.valueOf(tiers.getOrDefault(UpgradeId.MEMBERS, 0))),
                Map.entry("warps_tier", String.valueOf(tiers.getOrDefault(UpgradeId.WARPS, 0))),
                Map.entry("spawner_tier", String.valueOf(tiers.getOrDefault(UpgradeId.SPAWNER_RATES, 0))),
                Map.entry("generator_tier", String.valueOf(tiers.getOrDefault(UpgradeId.ORE_GENERATOR, 0))),
                Map.entry("vault_tier", String.valueOf(tiers.getOrDefault(UpgradeId.VAULT_PAGES, 0))),
                Map.entry("vault_pages", String.valueOf(vaultPages)),
                Map.entry("crop_tier", String.valueOf(tiers.getOrDefault(UpgradeId.CROP_GROWTH, 0))));
    }

    public static final String UPGRADES = "island-upgrades";

    public static final String SETTINGS = "island-settings";

    public void open(Player player) {
        drawing.show(player, "island-main", false, () -> {});
    }

    volatile java.util.function.@Nullable Consumer<Player> noIsland;

    public void useNoIsland(java.util.function.@Nullable Consumer<Player> noIsland) {
        this.noIsland = noIsland;
    }

    public boolean hasWindow(String specId) {
        SkyblockMenuEngine engine = this.menuEngine;
        return engine != null && engine.has(specId);
    }

    public void openWindow(Player player, String specId, Runnable otherwise) {
        drawing.show(player, specId, false, Objects.requireNonNull(otherwise, "otherwise must not be null"));
    }

    public void refresh(Player player, String specId) {
        refresh(player, specId, UnaryOperator.identity());
    }

    public void refresh(Player player, String specId, UnaryOperator<Map<String, String>> extend) {
        drawing.show(player, specId, true, () -> {}, Objects.requireNonNull(extend, "extend must not be null"));
    }

    volatile @Nullable Function<java.util.UUID, Map<String, String>> carried;

    public void useCarried(@Nullable Function<java.util.UUID, Map<String, String>> carried) {
        this.carried = carried;
    }

    public SimpleGui buildGui(
            Player player,
            Island island,
            @Nullable IslandBank bank,
            Map<UpgradeId, Integer> upgrades,
            Optional<IslandLocation> optLoc) {

        SimpleGui gui = Guis.gui()
                .title(MenuTitles.centre(messages.renderPlain(player, "menu.control.title")))
                .rows(4)
                .build();
        gui.filler().fill(GuiItem.display(SkyblockTiles.filler()));

        Map<String, String> values = new HashMap<>(drawing.liveValues(player, island, bank, upgrades, 1));
        values.put("owner", island.ownerPlayerUuid().value().toString().substring(0, 8));
        TagResolver[] live = SkyblockTiles.arguments(values);
        SkyblockTiles tiles = new SkyblockTiles(messages);

        gui.set(
                10,
                GuiItem.display(tiles.item(
                        Material.GRASS_BLOCK,
                        player,
                        "tile:4 @menu.control.overview owner members centre radius",
                        live)));
        gui.set(
                11,
                hint(
                        tiles.item(Material.GOLD_INGOT, player, "tile:money @menu.control.bank balance crystals", live),
                        player,
                        "menu.control.bank_hint"));
        gui.set(
                12,
                hint(
                        tiles.item(Material.NETHER_STAR, player, "tile:6 @menu.control.upgrades size spawner", live),
                        player,
                        "menu.control.upgrades_hint"));
        gui.set(
                13,
                hint(
                        tiles.item(Material.OAK_SAPLING, player, "tile:3 @menu.control.biome", live),
                        player,
                        "menu.control.biome_hint"));
        gui.set(
                14,
                hint(
                        tiles.item(Material.PLAYER_HEAD, player, "tile:1 @menu.control.members count", live),
                        player,
                        "menu.control.members_hint"));
        gui.set(
                15,
                hint(
                        tiles.item(Material.REDSTONE_TORCH, player, "tile:2 @menu.control.settings", live),
                        player,
                        "menu.control.settings_hint"));
        gui.set(16, GuiItem.button(tiles.item(Material.COMPASS, player, "tile:4 @menu.control.home", live), e -> {
            player.closeInventory();
            if (optLoc.isPresent()) {
                IslandLocation loc = optLoc.get();
                World world = Bukkit.getWorld(worldName);
                if (world != null) {
                    Location target = new Location(
                            world, loc.spawnX(), loc.spawnY(), loc.spawnZ(), loc.spawnYaw(), loc.spawnPitch());
                    var unused = player.teleportAsync(target);
                    messages.send(player, "menu.control.home_success");
                } else {
                    messages.send(player, "menu.control.home_world_unloaded");
                }
            } else {
                messages.send(player, "menu.control.home_missing");
            }
        }));
        return gui;
    }

    private GuiItem hint(ItemStack tile, Player player, String key) {
        return GuiItem.button(tile, e -> {
            player.closeInventory();
            messages.send(player, key);
        });
    }
}
