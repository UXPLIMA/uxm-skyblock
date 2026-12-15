package com.uxplima.uxmskyblock.bukkit.oneblock;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.bukkit.menu.SkyblockMenuEngine;
import com.uxplima.uxmskyblock.core.application.island.IslandStoragePort;
import com.uxplima.uxmskyblock.core.application.oneblock.OneBlockProgressPort;
import com.uxplima.uxmskyblock.core.application.oneblock.OneBlockService;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import com.uxplima.uxmskyblock.core.domain.oneblock.OneBlockPhases;
import org.jspecify.annotations.Nullable;

public final class OneBlockPanel {

    public static final String MENU = "island-oneblock";

    private final OneBlockService service;
    private final IslandStoragePort islands;
    private final SchedulerPort scheduler;
    private final Messages messages;
    private final Function<UUID, Optional<ProfileId>> activeProfile;
    private @Nullable SkyblockMenuEngine engine;
    private volatile java.util.function.@Nullable Supplier<com.uxplima.uxmskyblock.bukkit.config.OneBlockConfiguration>
            config;
    private volatile @Nullable OneBlockProgressBars bars;
    private volatile @Nullable OneBlockPhasesMenu phasesMenu;
    private volatile com.uxplima.uxmskyblock.core.application.oneblock.@Nullable OneBlockContributions contributions;
    private volatile Function<UUID, String> names = OneBlockPanel::nameOf;

    private interface Read {
        void shown(IslandId islandId, OneBlockPhases way, long broken);
    }

    static final String SWITCH_BAR = "skyblock:oneblock-bar";

    static final String PHASES = "skyblock:oneblock-phases";

    public OneBlockPanel(
            OneBlockService service,
            IslandStoragePort islands,
            SchedulerPort scheduler,
            Messages messages,
            Function<UUID, Optional<ProfileId>> activeProfile) {
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.islands = Objects.requireNonNull(islands, "islands must not be null");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.activeProfile = Objects.requireNonNull(activeProfile, "activeProfile must not be null");
    }

    public void useConfiguration(
            java.util.function.Supplier<com.uxplima.uxmskyblock.bukkit.config.OneBlockConfiguration> config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    public void useBars(OneBlockProgressBars bars) {
        this.bars = Objects.requireNonNull(bars, "bars must not be null");
    }

    public void useContributions(
            com.uxplima.uxmskyblock.core.application.oneblock.OneBlockContributions contributions) {
        this.contributions = Objects.requireNonNull(contributions, "contributions must not be null");
    }

    void useNames(Function<UUID, String> names) {
        this.names = Objects.requireNonNull(names, "names must not be null");
    }

    public void usePhasesMenu(OneBlockPhasesMenu phasesMenu) {
        this.phasesMenu = Objects.requireNonNull(phasesMenu, "phasesMenu must not be null");
    }

    public void useMenuEngine(@Nullable SkyblockMenuEngine engine) {
        this.engine = engine;
        if (engine != null) {
            engine.action(SWITCH_BAR, ctx -> {
                OneBlockProgressBars shown = bars;
                if (shown != null) {
                    ctx.player().closeInventory();
                    shown.switchFor(ctx.player());
                }
            });
            engine.action(PHASES, ctx -> {
                OneBlockPhasesMenu listed = phasesMenu;
                if (listed != null) {
                    read(ctx.player(), (islandId, way, broken) -> listed.show(ctx.player(), way, broken));
                }
            });
        }
    }

    public void open(Player player) {
        read(player, (islandId, way, broken) -> show(player, islandId, way, broken));
    }

    private void read(Player player, Read shown) {
        Objects.requireNonNull(player, "player must not be null");
        PlayerUuid playerUuid = new PlayerUuid(player.getUniqueId());
        Optional<ProfileId> profile = activeProfile.apply(player.getUniqueId());
        if (profile.isEmpty()) {
            messages.send(player, "error.session_not_active");
            return;
        }
        scheduler.async(() -> {
            Optional<IslandId> islandId = islands.findIslandIdByProfileId(profile.get());
            if (islandId.isEmpty()) {
                scheduler.onEntity(playerUuid, () -> messages.send(player, "error.no_island"));
                return;
            }
            Optional<OneBlockProgressPort.OneBlockIsland> oneBlock = service.island(islandId.get());
            OneBlockPhases way = service.phasesOf(islandId.get()).orElse(service.phases());
            scheduler.onEntity(playerUuid, () -> {
                if (oneBlock.isEmpty()) {
                    messages.send(player, "oneblock.not_oneblock");
                } else {
                    shown.shown(islandId.get(), way, oneBlock.get().blocksBroken());
                }
            });
        });
    }

    void show(Player player, IslandId islandId, OneBlockPhases way, long broken) {
        Map<String, String> values = values(player, islandId, way, broken);
        SkyblockMenuEngine menus = this.engine;
        if (menus != null && menus.open(player, MENU, values)) {
            return;
        }
        TagResolver.Builder tags = TagResolver.builder();
        values.forEach((name, value) -> tags.resolver(Placeholder.unparsed(name, value)));
        messages.send(player, "oneblock.standing", tags.build());
    }

    public Map<String, String> values(@Nullable Audience viewer, long broken) {
        return values(viewer, service.phases(), broken);
    }

    Map<String, String> values(@Nullable Audience viewer, OneBlockPhases phases, long broken) {
        return values(viewer, null, phases, broken);
    }

    Map<String, String> values(
            @Nullable Audience viewer, @Nullable IslandId islandId, OneBlockPhases phases, long broken) {
        OneBlockPhases.Position at = phases.positionAt(broken);
        String key = at.phase().key();
        long into = at.intoPhase();
        long length = at.phaseLength();
        Map<String, String> values = new LinkedHashMap<>();
        Audience audience = viewer == null ? Audience.empty() : viewer;
        values.put("phase", messages.named(audience, "oneblock.phases", key, key));
        values.put("phase_id", key);
        values.put("phase_number", Integer.toString(at.index() + 1));
        values.put("phase_count", Integer.toString(phases.phases().size()));
        values.put("blocks_broken", Long.toString(broken));
        values.put("phase_blocks", Long.toString(into));
        values.put("phase_length", Long.toString(length));
        values.put("phase_left", Long.toString(Math.max(0, length - into)));
        values.put("phase_percent", Long.toString(length <= 0 ? 100 : Math.min(100, into * 100 / length)));
        String next = nextPhase(phases, at);
        values.put("next_phase", next.isEmpty() ? "" : messages.named(audience, "oneblock.phases", next, next));
        values.put("next_phase_id", next);
        values.put("next_moment", nextMoment(key, into));
        values.put("cycle", Long.toString(phases.cycleOf(broken) + 1));
        OneBlockProgressBars shown = bars;
        values.put(
                "bar",
                shown != null && viewer instanceof Player player ? shown.named(player, shown.shownTo(player)) : "");
        members(values, viewer, islandId);
        return values;
    }

    private void members(Map<String, String> values, @Nullable Audience viewer, @Nullable IslandId islandId) {
        var counted = contributions;
        if (counted == null || islandId == null) {
            values.put("my_breaks", "0");
            values.put("top_member", "");
            values.put("top_member_breaks", "");
            return;
        }
        values.put(
                "my_breaks",
                viewer instanceof Player player
                        ? Long.toString(counted.of(islandId, new PlayerUuid(player.getUniqueId())))
                        : "0");
        var most = counted.of(islandId).stream().findFirst();
        values.put(
                "top_member", most.map(one -> names.apply(one.player().value())).orElse(""));
        values.put(
                "top_member_breaks",
                most.map(one -> Long.toString(one.breaks())).orElse(""));
    }

    private static String nameOf(UUID uuid) {
        String name = org.bukkit.Bukkit.getOfflinePlayer(uuid).getName();
        return name != null ? name : uuid.toString().substring(0, 8);
    }

    private static String nextPhase(OneBlockPhases phases, OneBlockPhases.Position at) {
        int after = at.index() + 1;
        if (after < phases.phases().size()) {
            return phases.phases().get(after).key();
        }
        return phases.afterTheLast() == OneBlockPhases.AfterTheLast.REPEAT
                ? phases.phases().getFirst().key()
                : "";
    }

    private String nextMoment(String phase, long into) {
        var files = config;
        if (files == null) {
            return "";
        }
        return files.get().moments().getOrDefault(phase, Map.of()).keySet().stream()
                .filter(at -> at > into)
                .min(Long::compare)
                .map(at -> Long.toString(at - into))
                .orElse("");
    }

    public @Nullable String placeholder(@Nullable OfflinePlayer player, UUID islandId, String name) {
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Optional<OneBlockProgressPort.OneBlockIsland> held = service.inMemory(IslandId.of(islandId));
        if (name.equals("is_oneblock")) {
            return Boolean.toString(held.isPresent());
        }
        Player online = player == null ? null : player.getPlayer();
        Map<String, String> values = values(
                online,
                IslandId.of(islandId),
                service.phasesInMemory(IslandId.of(islandId)).orElse(service.phases()),
                held.map(OneBlockProgressPort.OneBlockIsland::blocksBroken).orElse(0L));
        if (!values.containsKey(name)) {
            return null;
        }
        return held.isPresent() ? values.get(name) : "";
    }
}
