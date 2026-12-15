package com.uxplima.uxmskyblock.bukkit.chunkblock;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.bukkit.config.EffectsConfiguration;
import com.uxplima.uxmskyblock.bukkit.effect.InteractionEffectPlayer;
import com.uxplima.uxmskyblock.bukkit.effect.InteractionEffects;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkTier;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkTiers;

public final class ChunkRewards implements BiConsumer<Player, ChunkTier> {

    private final InteractionEffects rewards;
    private final InteractionEffectPlayer player;

    public ChunkRewards(ChunkTiers tiers, InteractionEffectPlayer player) {
        Objects.requireNonNull(tiers, "tiers must not be null");
        this.player = Objects.requireNonNull(player, "player must not be null");
        Map<String, com.uxplima.uxmlib.condition.action.ActionList> byTier = new LinkedHashMap<>();
        for (ChunkTier tier : tiers.all()) {
            byTier.put(
                    tier.id(), EffectsConfiguration.parseAll("the rewards of the grade " + tier.id(), tier.rewards()));
        }
        this.rewards = new InteractionEffects(byTier);
    }

    @Override
    public void accept(Player opener, ChunkTier tier) {
        player.fire(rewards, tier.id(), opener);
    }

    int lines(String id) {
        return rewards.of(id).actions().size();
    }
}
