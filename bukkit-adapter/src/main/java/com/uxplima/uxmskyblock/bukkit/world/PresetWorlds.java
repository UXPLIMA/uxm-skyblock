package com.uxplima.uxmskyblock.bukkit.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

import org.bukkit.Bukkit;

import com.uxplima.uxmlib.common.ServerVersion;
import com.uxplima.uxmskyblock.core.domain.preset.StarterPreset;

public final class PresetWorlds {

    private final String islandWorld;
    private final Predicate<String> loaded;
    private final boolean folia;

    public PresetWorlds(String islandWorld, Predicate<String> loaded, boolean folia) {
        this.islandWorld = Objects.requireNonNull(islandWorld, "islandWorld must not be null");
        this.loaded = Objects.requireNonNull(loaded, "loaded must not be null");
        this.folia = folia;
    }

    public static PresetWorlds ofServer(String islandWorld) {
        return new PresetWorlds(islandWorld, name -> Bukkit.getWorld(name) != null, ServerVersion.isFolia());
    }

    public boolean playable(StarterPreset preset) {
        return loaded.test(preset.worldOr(islandWorld));
    }

    public List<StarterPreset> playable(List<StarterPreset> presets) {
        return presets.stream().filter(this::playable).toList();
    }

    public List<String> notes(List<StarterPreset> presets) {
        List<String> notes = new ArrayList<>();
        for (StarterPreset preset : presets) {
            if (playable(preset)) {
                continue;
            }
            String world = preset.worldOr(islandWorld);
            notes.add("Islands of the kind '" + preset.id() + "' are not offered: they are made in the world '" + world
                    + "', which this server has not loaded. "
                    + (folia
                            ? "A Folia server runs one world with its Nether and End and cannot open another, so"
                                    + " this kind stays off here. A network plays it on a Paper or Leaf server."
                            : "Make that world, or name a loaded one as world for this kind in"
                                    + " modules/presets.conf, and restart."));
        }
        return List.copyOf(notes);
    }
}
