package com.uxplima.uxmskyblock.bukkit.oneblock;

import java.util.Objects;

import org.bukkit.Material;

import com.uxplima.uxmskyblock.bukkit.schematic.IslandStart;
import com.uxplima.uxmskyblock.core.application.gamemode.CreationActionProvider;
import com.uxplima.uxmskyblock.core.application.oneblock.OneBlockContributions;
import com.uxplima.uxmskyblock.core.application.oneblock.OneBlockService;
import org.jspecify.annotations.Nullable;

public final class OneBlockStart implements CreationActionProvider<IslandStart> {

    public static final String ACTION = "uxm:oneblock";

    private final OneBlockService service;
    private final OneBlockDraws draws;
    private final @Nullable OneBlockBiomes biomes;
    private final @Nullable OneBlockContributions contributions;

    public OneBlockStart(OneBlockService service) {
        this(service, OneBlockDraws.PLAIN, null, null);
    }

    public OneBlockStart(
            OneBlockService service,
            OneBlockDraws draws,
            @Nullable OneBlockBiomes biomes,
            @Nullable OneBlockContributions contributions) {
        this.service = Objects.requireNonNull(service, "service must not be null");
        this.draws = Objects.requireNonNull(draws, "draws must not be null");
        this.biomes = biomes;
        this.contributions = contributions;
    }

    @Override
    public String actionId() {
        return ACTION;
    }

    @Override
    public void apply(IslandStart start) {
        String first = service.start(start.islandId(), start.centerX(), start.y(), start.centerZ());
        if (contributions != null) {
            contributions.start(start.islandId());
        }
        draws.lay(start.world(), start.centerX(), start.y(), start.centerZ(), first);
        var unused = draws.fill(
                start.world(),
                start.centerX(),
                start.y(),
                start.centerZ(),
                first,
                service.phases().phases().getFirst().key());
        if (biomes != null) {
            biomes.paint(
                    start.islandId(),
                    start.world(),
                    start.centerX(),
                    start.centerZ(),
                    service.phases().phases().getFirst().key());
        }
    }

    static Material blockOf(String drawn) {
        Material material = Material.matchMaterial(drawn);
        return material != null && material.isBlock() ? material : Material.DIRT;
    }
}
