package com.uxplima.uxmskyblock.bukkit.acid;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.uxplima.uxmskyblock.bukkit.config.AcidIslandConfiguration;

public final class SulfurSeaPack {

    public static final String ID = "sulfur_sea";

    static final int FORMAT = 107;

    private SulfurSeaPack() {}

    public static void write(Path folder, AcidIslandConfiguration.Look look) throws IOException {
        Files.createDirectories(folder);
        Files.writeString(folder.resolve("pack.mcmeta"), mcmeta(), StandardCharsets.UTF_8);
        Path biomes = folder.resolve("data/uxmskyblock/worldgen/biome");
        Files.createDirectories(biomes);
        Files.writeString(biomes.resolve("sulfur_sea.json"), biome(look), StandardCharsets.UTF_8);
    }

    static String mcmeta() {
        return """
                {
                  "pack": {
                    "description": "The sulfur sea of uxmSkyblock's AcidIsland islands",
                    "min_format": %d,
                    "max_format": 1000
                  }
                }
                """.formatted(FORMAT);
    }

    static String biome(AcidIslandConfiguration.Look look) {
        return """
                {
                  "has_precipitation": true,
                  "temperature": 0.8,
                  "downfall": 0.4,
                  "attributes": {
                    "minecraft:visual/sky_color": "%s",
                    "minecraft:visual/fog_color": "%s",
                    "minecraft:visual/water_fog_color": "%s"
                  },
                  "effects": {
                    "water_color": "%s"
                  },
                  "carvers": [],
                  "features": [],
                  "spawn_costs": {},
                  "spawners": {
                    "ambient": [],
                    "axolotls": [],
                    "creature": [],
                    "misc": [],
                    "monster": [],
                    "underground_water_creature": [],
                    "water_ambient": [],
                    "water_creature": []
                  }
                }
                """.formatted(look.sky(), look.fog(), look.waterFog(), look.water());
    }
}
