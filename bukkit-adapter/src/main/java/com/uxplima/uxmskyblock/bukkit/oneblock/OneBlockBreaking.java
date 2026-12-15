package com.uxplima.uxmskyblock.bukkit.oneblock;

import java.util.Map;

import org.bukkit.World;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.uxplima.uxmskyblock.bukkit.mission.ModeMissions;
import com.uxplima.uxmskyblock.core.application.oneblock.OneBlockService;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.Island;
import com.uxplima.uxmskyblock.core.domain.mission.MissionTriggerType;

final class OneBlockBreaking {

    private final OneBlockListener host;

    OneBlockBreaking(OneBlockListener host) {
        this.host = host;
    }

    void counted(Island owner, Player player, World world, int x, int y, int z, OneBlockService.Broken next) {
        var members = host.contributions;
        if (members != null) {
            members.count(
                    owner.id(), new com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid(player.getUniqueId()));
        }
        OneBlockPauses waits = host.pauses;
        OneBlockDraws ahead = host.draws;
        OneBlockProgressBars shown = host.bars;
        if (shown != null) {
            host.scheduler.onEntity(player.getUniqueId(), () -> shown.show(player, next.position()));
        }
        for (OneBlockService.Coming coming : next.coming()) {
            if (!ahead.hostile(coming.creature())) {
                continue;
            }
            net.kyori.adventure.text.Component creature = ahead.creatureName(coming.creature(), player);
            host.messages.send(
                    player,
                    "oneblock.creature_coming",
                    Placeholder.component("creature", creature),
                    Placeholder.unparsed("breaks", Long.toString(coming.inBreaks())));
            host.effectPlayer.fire(
                    host.effects,
                    "oneblock-creature-coming",
                    player,
                    Map.of(
                            "creature",
                            ahead.plainCreatureName(coming.creature()),
                            "breaks",
                            Long.toString(coming.inBreaks())));
        }
        OneBlockDraws drawn = host.draws;
        OneBlockMoments happens = host.moments;
        IslandId islandId = owner.id();
        String phase = next.position().phase().key();
        java.time.Duration pause = waits != null && next.phaseBegan() ? waits.pauseOf(phase) : java.time.Duration.ZERO;
        OneBlockBiomes painted = host.biomes;
        if (painted != null && next.phaseBegan()) {
            painted.began(owner, world, x, z, phase);
        }
        String momentKey = "moment:" + next.position().intoPhase();
        java.util.Optional<com.uxplima.uxmskyblock.bukkit.config.OneBlockMoment> moment =
                happens == null || !pause.isZero()
                        ? java.util.Optional.empty()
                        : happens.at(phase, next.position().intoPhase())
                                .filter(m -> host.service.claim(islandId, phase, momentKey, next.nextCycle()));
        host.scheduler.onRegion(world.getName(), x >> 4, z >> 4, () -> {
            OneBlockBlockLines over = host.blockLines;
            if (waits != null && !pause.isZero()) {
                if (over != null) {
                    over.take(islandId);
                }
                waits.begin(islandId, phase, pause, world, x, y, z);
                OneBlockListener.putBackOnTop(world, x, y, z);
                return;
            }
            if (over != null) {
                over.show(islandId, world, x, y, z, next.position(), player);
            }
            String rarity = OneBlockListener.comeBack(
                    drawn,
                    world,
                    x,
                    y,
                    z,
                    next,
                    player,
                    moment.map(m -> m.block()).orElse(null));
            if (rarity != null) {
                host.scheduler.onEntity(
                        player.getUniqueId(), () -> host.effectPlayer.fire(host.effects, rarity, player));
            }
            if (happens != null) {
                moment.ifPresent(m -> happens.inTheWorld(drawn, m, world, x, y, z, player));
            }
        });
        if (happens != null) {
            moment.ifPresent(m -> host.paid(
                    islandId,
                    phase,
                    momentKey,
                    next.nextCycle(),
                    player,
                    () -> happens.forTheBreaker(
                            host.effectPlayer,
                            host.effects,
                            m,
                            player,
                            Map.of(
                                    "phase",
                                    phase,
                                    "break",
                                    Long.toString(next.position().intoPhase()),
                                    "cycle",
                                    Long.toString(next.nextCycle() + 1)))));
        }
        OneBlockPhaseLists lists = host.phaseLists;
        String of = next.finished()
                .map(com.uxplima.uxmskyblock.core.domain.oneblock.OneBlockPhase::key)
                .orElse(phase);
        if (lists != null && lists.lucky(of, host.luck.getAsDouble())) {
            Map<String, String> lucky = Map.of(
                    "phase",
                    of,
                    "break",
                    Long.toString(next.finished()
                            .map(com.uxplima.uxmskyblock.core.domain.oneblock.OneBlockPhase::blocks)
                            .orElse(next.position().intoPhase())),
                    "cycle",
                    Long.toString(next.cycle() + 1));
            if (!lists.run(
                    host.effectPlayer,
                    of,
                    com.uxplima.uxmskyblock.bukkit.config.OneBlockLists.LUCKY,
                    owner,
                    player,
                    lucky)) {
                host.effectPlayer.fire(host.effects, "oneblock-lucky-break", player, lucky);
            }
        }
        ModeMissions counts = host.missions;
        counts.counted(
                player,
                MissionTriggerType.ONEBLOCK_BREAK,
                next.finished().orElse(next.position().phase()).key(),
                1L);
        if (next.phaseBegan()) {
            counts.counted(
                    player,
                    MissionTriggerType.ONEBLOCK_PHASE,
                    next.position().phase().key(),
                    1L);
            OneBlockPhaseLists written = host.phaseLists;
            String cycle = Long.toString(next.cycle() + 1);
            next.finished().ifPresent(finished -> {
                Map<String, String> says = Map.of("phase", finished.key(), "cycle", cycle);
                host.pay(islandId, finished.key(), "finished", next.cycle(), player, () -> {
                    if (written == null
                            || !written.run(host.effectPlayer, finished.key(), "finished", owner, player, says)) {
                        host.effectPlayer.fire(host.effects, "oneblock-phase-finished", player, says);
                    }
                });
                if (written != null && next.cycle() == 0) {
                    host.pay(
                            islandId,
                            finished.key(),
                            "first-finished",
                            0,
                            player,
                            () -> written.run(
                                    host.effectPlayer, finished.key(), "first-finished", owner, player, says));
                }
            });
            host.messages.send(
                    player, "oneblock.phase_began", Placeholder.unparsed("phase", host.phaseTitle(player, next)));
            Map<String, String> began = Map.of(
                    "phase",
                    next.position().phase().key(),
                    "blocks",
                    Long.toString(next.position().phaseLength()),
                    "cycle",
                    Long.toString(next.nextCycle() + 1));
            host.pay(islandId, phase, "began", next.nextCycle(), player, () -> {
                if (written == null || !written.run(host.effectPlayer, phase, "began", owner, player, began)) {
                    host.effectPlayer.fire(host.effects, "oneblock-phase-began", player, began);
                }
            });
        }
    }
}
