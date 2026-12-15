package com.uxplima.uxmskyblock.bukkit.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.uxplima.uxmlib.gui.Guis;
import com.uxplima.uxmlib.gui.SimpleGui;
import com.uxplima.uxmlib.gui.item.GuiItem;
import com.uxplima.uxmlib.gui.style.MenuTitles;
import com.uxplima.uxmskyblock.bukkit.bedrock.BedrockFormService;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.inventory.TradableStacks;
import com.uxplima.uxmskyblock.bukkit.session.PlayerSessionCoordinator;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.application.mission.IslandMissionService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.mission.MissionDefinition;
import com.uxplima.uxmskyblock.core.domain.mission.MissionProgress;
import com.uxplima.uxmskyblock.core.domain.mission.MissionTriggerType;
import org.jspecify.annotations.Nullable;

public final class IslandMissionsMenu {

    private final MissionHandIns handIns = new MissionHandIns(this);

    final IslandMissionService missionService;
    private final IslandStoragePort islandStoragePort;
    private final @Nullable PlayerSessionCoordinator sessionCoordinator;
    final SchedulerPort schedulerPort;
    final Messages messages;
    private @Nullable BedrockFormService bedrockFormService;

    private volatile @Nullable Consumer<Player> wayBack;

    private volatile @Nullable SkyblockMenuEngine menuEngine;

    static final String FILE = "island-mission-list";

    static final String MISSIONS = "skyblock:mission-list";

    record Drawn(MissionDefinition definition, long counted, boolean completed) {}

    public IslandMissionsMenu(
            IslandMissionService missionService,
            IslandStoragePort islandStoragePort,
            @Nullable PlayerSessionCoordinator sessionCoordinator,
            SchedulerPort schedulerPort,
            Messages messages,
            @Nullable BedrockFormService bedrockFormService) {
        this.missionService = Objects.requireNonNull(missionService, "missionService must not be null");
        this.islandStoragePort = Objects.requireNonNull(islandStoragePort, "islandStoragePort must not be null");
        this.sessionCoordinator = sessionCoordinator;
        this.schedulerPort = Objects.requireNonNull(schedulerPort, "schedulerPort must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.bedrockFormService = bedrockFormService;
    }

    public void setBedrockFormService(@Nullable BedrockFormService bedrockFormService) {
        this.bedrockFormService = bedrockFormService;
    }

    public void open(Player player) {
        open(player, null);
    }

    public void open(Player player, com.uxplima.uxmskyblock.core.domain.mission.@Nullable MissionRepeat which) {
        UUID rawUuid = player.getUniqueId();
        PlayerUuid playerUuid = new PlayerUuid(rawUuid);
        Optional<ProfileId> activeOpt =
                sessionCoordinator != null ? sessionCoordinator.activeProfile(rawUuid) : Optional.empty();

        if (activeOpt.isEmpty()) {
            player.sendMessage(
                    messages.render(player, "error.session_not_active").decoration(TextDecoration.ITALIC, false));
            return;
        }

        ProfileId profileId = activeOpt.get();
        schedulerPort.async(() -> {
            Optional<IslandId> optIslandId = islandStoragePort.findIslandIdByProfileId(profileId);
            if (optIslandId.isEmpty()) {
                schedulerPort.onEntity(playerUuid, () -> {
                    if (player.isOnline()) {
                        player.sendMessage(messages.render(player, "menu.control.no_island")
                                .decoration(TextDecoration.ITALIC, false));
                    }
                });
                return;
            }

            IslandId islandId = optIslandId.get();
            Map<com.uxplima.uxmskyblock.core.domain.mission.MissionId, MissionProgress> progressMap =
                    missionService.currentProgress(islandId, profileId, java.time.Instant.now());
            List<MissionDefinition> all =
                    missionService.offeredMissions(islandId, profileId, java.time.Instant.now()).stream()
                            .filter(def -> which == null || def.repeat() == which)
                            .sorted(java.util.Comparator.comparingInt(
                                            (MissionDefinition def) -> kindOrder(def.repeat()))
                                    .thenComparing(MissionDefinition::branch)
                                    .thenComparing(def -> def.id().value()))
                            .toList();

            schedulerPort.onEntity(playerUuid, () -> {
                if (!player.isOnline()) {
                    return;
                }
                BedrockFormService forms = this.bedrockFormService;
                if (forms != null && forms.isBedrock(player)) {
                    openForm(forms, player, islandId, profileId, progressMap, all);
                    return;
                }
                SkyblockMenuEngine engine = this.menuEngine;
                if (engine != null
                        && engine.open(
                                player,
                                FILE,
                                Map.of(
                                        "island",
                                        islandId.value().toString(),
                                        "profile",
                                        profileId.value().toString()),
                                Map.of(MISSIONS, rows(player, progressMap, all)))) {
                    return;
                }
                SimpleGui gui = buildGui(player, islandId, profileId, progressMap, all);
                gui.open(player);
            });
        });
    }

    private void openForm(
            BedrockFormService forms,
            Player player,
            IslandId islandId,
            ProfileId profileId,
            Map<com.uxplima.uxmskyblock.core.domain.mission.MissionId, MissionProgress> progressMap,
            List<MissionDefinition> all) {
        List<BedrockFormService.Choice> choices = new ArrayList<>();
        for (MissionDefinition def : all) {
            MissionProgress progress = progressMap.get(def.id());
            long count = progress != null ? progress.progressCount() : 0L;
            boolean completed = progress != null && progress.completed();
            Component status = completed
                    ? messages.renderPlain(player, "menu.missions.status_completed")
                    : messages.renderPlain(
                            player,
                            "menu.missions.status_open",
                            Placeholder.unparsed("count", Long.toString(count)),
                            Placeholder.unparsed("required", def.requiredAmount() + lineCounts(def, progressMap)));
            String label = com.uxplima.uxmskyblock.bukkit.bedrock.FormText.of(messages.renderPlain(
                    player,
                    "menu.missions.form_button",
                    Placeholder.unparsed("mission", messages.words(player, def.displayName())),
                    Placeholder.component("status", status)));
            boolean submittable = !completed && def.triggerType() == MissionTriggerType.ITEM_SUBMIT;
            long drawnWith = count;
            choices.add(new BedrockFormService.Choice(label, () -> {
                if (submittable) {
                    handIns.handleManualItemSubmission(player, islandId, profileId, def, drawnWith);
                }
            }));
        }
        forms.openChoiceForm(player, "menu.missions.title", "menu.missions.form_body", choices);
    }

    public SimpleGui buildGui(
            Player player,
            IslandId islandId,
            ProfileId profileId,
            Map<com.uxplima.uxmskyblock.core.domain.mission.MissionId, MissionProgress> progressMap,
            List<MissionDefinition> all) {
        SimpleGui gui = Guis.gui()
                .title(MenuTitles.centre(messages.renderPlain(player, "menu.missions.title")))
                .rows(6)
                .build();
        gui.filler().fill(GuiItem.display(SkyblockTiles.filler()));

        SkyblockTiles tiles = new SkyblockTiles(messages);
        int slot = 10;
        for (MissionDefinition def : all) {
            if (slot > 43) break;
            if (slot % 9 == 8) slot += 2;

            MissionProgress progress = progressMap.get(def.id());
            long count = progress != null ? progress.progressCount() : 0L;
            boolean completed = progress != null && progress.completed();
            boolean submits = !completed && def.triggerType() == MissionTriggerType.ITEM_SUBMIT;

            Material icon = iconOf(def, completed);

            Component status = completed
                    ? messages.renderPlain(player, "menu.missions.status_completed")
                    : messages.renderPlain(
                            player,
                            "menu.missions.status_open",
                            Placeholder.unparsed("count", Long.toString(count)),
                            Placeholder.unparsed("required", def.requiredAmount() + lineCounts(def, progressMap)));

            String branch = def.branch().name();
            ItemStack item = tiles.item(
                    icon,
                    player,
                    "tile:" + colourOf(completed) + " @menu.missions.tile " + factsOf(def, completed),
                    Placeholder.unparsed("entry_mission", messages.words(player, def.displayName())),
                    Placeholder.unparsed("entry_description", messages.words(player, def.description())),
                    Placeholder.unparsed("entry_branch", messages.named(player, "missions.branches", branch, branch)),
                    Placeholder.component("entry_status", status),
                    Placeholder.unparsed(
                            "entry_crystals", Long.toString(def.reward().crystals())),
                    Placeholder.unparsed("entry_currency", money(def.reward().currencyMinorUnits())),
                    Placeholder.unparsed("entry_exp", Long.toString(def.reward().islandExp())));

            GuiItem guiItem = GuiItem.button(item, event -> {
                event.setCancelled(true);
                if (submits) {
                    handIns.handleManualItemSubmission(player, islandId, profileId, def, count);
                }
            });

            gui.set(slot++, guiItem);
        }

        Consumer<Player> back = this.wayBack;
        if (back != null) {
            gui.set(49, GuiItem.button(tiles.button(Material.FEATHER, player, "menu.button.back"), event -> {
                event.setCancelled(true);
                back.accept(player);
            }));
        }
        return gui;
    }

    public void useMenuEngine(@Nullable SkyblockMenuEngine engine) {
        this.menuEngine = engine;
        if (engine == null) {
            return;
        }
        engine.handedList(MISSIONS);
        engine.action(
                "skyblock:mission-submit",
                ctx -> MenuRow.handle(ctx.context(), Drawn.class)
                        .filter(drawn -> !drawn.completed()
                                && drawn.definition().triggerType() == MissionTriggerType.ITEM_SUBMIT)
                        .ifPresent(drawn -> {
                            Map<String, String> opened = ctx.context().arguments();
                            String island = opened.getOrDefault("island", "");
                            String profile = opened.getOrDefault("profile", "");
                            if (!island.isEmpty() && !profile.isEmpty()) {
                                handIns.handleManualItemSubmission(
                                        ctx.player(),
                                        IslandId.of(UUID.fromString(island)),
                                        new ProfileId(UUID.fromString(profile)),
                                        drawn.definition(),
                                        drawn.counted());
                            }
                        }));
    }

    List<MenuRow> rows(
            Player player,
            Map<com.uxplima.uxmskyblock.core.domain.mission.MissionId, MissionProgress> progressMap,
            List<MissionDefinition> all) {
        List<MenuRow> rows = new ArrayList<>(all.size());
        for (MissionDefinition def : all) {
            MissionProgress progress = progressMap.get(def.id());
            long count = progress != null ? progress.progressCount() : 0L;
            boolean completed = progress != null && progress.completed();
            String branch = def.branch().name();
            Map<String, String> words = new java.util.HashMap<>();
            words.put("material", iconOf(def, completed).name());
            words.put("colour", colourOf(completed));
            words.put("facts", factsOf(def, completed));
            words.put("mission", messages.words(player, def.displayName()));
            words.put("description", messages.words(player, def.description()));
            words.put("branch", messages.named(player, "missions.branches", branch, branch));
            words.put(
                    "repeat",
                    messages.words(
                            player,
                            "@menu.missions.repeats." + def.repeat().name().toLowerCase(Locale.ROOT)));
            words.put(
                    "status",
                    completed
                            ? "<key:menu.missions.status_completed>"
                            : count + " / " + def.requiredAmount() + lineCounts(def, progressMap));
            words.put("crystals", Long.toString(def.reward().crystals()));
            words.put("currency", money(def.reward().currencyMinorUnits()));
            words.put("exp", Long.toString(def.reward().islandExp()));
            rows.add(new MenuRow(words, new Drawn(def, count, completed)));
        }
        return List.copyOf(rows);
    }

    String lineCounts(
            MissionDefinition def,
            Map<com.uxplima.uxmskyblock.core.domain.mission.MissionId, MissionProgress> progressMap) {
        if (def.triggerType() != MissionTriggerType.LINES) {
            return "";
        }
        List<MissionDefinition> lines = missionService.linesOf(def.id());
        if (lines.isEmpty()) {
            return "";
        }
        List<String> each = new ArrayList<>();
        for (MissionDefinition line : lines) {
            MissionProgress progress = progressMap.get(line.id());
            long count = progress == null ? 0L : Math.min(progress.progressCount(), line.requiredAmount());
            each.add(count + "/" + line.requiredAmount());
        }
        return " (" + String.join(", ", each) + ")";
    }

    static int kindOrder(com.uxplima.uxmskyblock.core.domain.mission.MissionRepeat repeat) {
        return switch (repeat) {
            case DAILY -> 0;
            case WEEKLY -> 1;
            case ONCE -> 2;
        };
    }

    private static Material iconOf(MissionDefinition def, boolean completed) {
        return completed
                ? Material.ENCHANTED_BOOK
                : (def.triggerType() == MissionTriggerType.ITEM_SUBMIT ? Material.CHEST : Material.BOOK);
    }

    private static String colourOf(boolean completed) {
        return completed ? "good" : "0";
    }

    static String factsOf(MissionDefinition def, boolean completed) {
        StringBuilder facts = new StringBuilder("branch repeat progress");
        if (def.reward().crystals() > 0) {
            facts.append(" crystals");
        }
        if (def.reward().currencyMinorUnits() > 0) {
            facts.append(" currency");
        }
        if (def.reward().islandExp() > 0) {
            facts.append(" exp");
        }
        if (completed || def.triggerType() != MissionTriggerType.ITEM_SUBMIT) {
            facts.append(" -action");
        }
        return facts.toString();
    }

    private static String money(long minorUnits) {
        return com.uxplima.uxmskyblock.bukkit.i18n.MoneyText.of(minorUnits);
    }

    public void useWayBack(@Nullable Consumer<Player> wayBack) {
        this.wayBack = wayBack;
    }

    void returnItems(Player player, Material material, int amount) {
        if (amount <= 0) {
            return;
        }
        TradableStacks.give(player, material, amount);
    }

    void handleManualItemSubmission(
            Player player, IslandId islandId, ProfileId profileId, MissionDefinition def, long alreadyCounted) {
        handIns.handleManualItemSubmission(player, islandId, profileId, def, alreadyCounted);
    }
}
