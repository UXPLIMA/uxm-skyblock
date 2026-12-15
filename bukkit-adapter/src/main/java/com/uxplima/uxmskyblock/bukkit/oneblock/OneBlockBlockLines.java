package com.uxplima.uxmskyblock.bukkit.oneblock;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

import com.uxplima.uxmskyblock.bukkit.config.OneBlockConfiguration;
import com.uxplima.uxmskyblock.bukkit.i18n.Messages;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.oneblock.OneBlockPhases;

public final class OneBlockBlockLines {

    static final double RISE = 1.2;

    private final Supplier<OneBlockConfiguration> config;
    private final Messages messages;
    private final Predicate<Player> bedrock;
    private final OneBlockPauses.Lines lines;
    private final Map<IslandId, OneBlockPauses.Shown> shown = new ConcurrentHashMap<>();

    public OneBlockBlockLines(
            Supplier<OneBlockConfiguration> config,
            Messages messages,
            Predicate<Player> bedrock,
            OneBlockPauses.Lines lines) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.messages = Objects.requireNonNull(messages, "messages must not be null");
        this.bedrock = Objects.requireNonNull(bedrock, "bedrock must not be null");
        this.lines = Objects.requireNonNull(lines, "lines must not be null");
    }

    public void show(IslandId islandId, World world, int x, int y, int z, OneBlockPhases.Position at, Player breaker) {
        if (!config.get().display().line()) {
            take(islandId);
            return;
        }
        String phase = at.phase().key();
        Function<Player, Component> line = viewer -> messages.renderPlain(
                viewer,
                "oneblock.bar.over_block",
                Placeholder.unparsed("phase", messages.named(viewer, "oneblock.phases", phase, phase)),
                Placeholder.unparsed("broken", Long.toString(at.intoPhase())),
                Placeholder.unparsed("length", Long.toString(at.phaseLength())));
        OneBlockPauses.Shown now = shown.get(islandId);
        if (now != null && now.showing()) {
            now.say(line);
        } else {
            shown.put(islandId, lines.show(world, new Location(world, x + 0.5, y + 1 + RISE, z + 0.5), line));
        }
        if (bedrock.test(breaker)) {
            breaker.sendActionBar(line.apply(breaker));
        }
    }

    public void take(IslandId islandId) {
        OneBlockPauses.Shown gone = shown.remove(islandId);
        if (gone != null) {
            gone.remove();
        }
    }
}
