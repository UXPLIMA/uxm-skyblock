package com.uxplima.uxmskyblock.bukkit.poseidon;

import java.util.Optional;

@FunctionalInterface
public interface WreckTemplates {

    Optional<WreckTemplate> load(String key);
}
