package com.uxplima.uxmskyblock.core.domain.boxed;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record BoxRules(
        int startRadius,
        int blocksPerAdvancement,
        int maxRadius,
        Map<String, Integer> worth,
        List<String> ignored,
        AdvancementWorth scoring) {

    public BoxRules {
        worth = Map.copyOf(worth);
        ignored = List.copyOf(ignored);
        Objects.requireNonNull(scoring, "scoring must not be null");
        if (startRadius < 1 || maxRadius < startRadius) {
            throw new IllegalArgumentException("the box starts at least 1 across its radius and never shrinks past it");
        }
        if (blocksPerAdvancement < 0 || worth.values().stream().anyMatch(blocks -> blocks < 0)) {
            throw new IllegalArgumentException("an advancement pushes the box out by 0 or more blocks");
        }
    }

    public static BoxRules shipped() {
        return new BoxRules(5, 1, 400, Map.of(), List.of("minecraft:recipes/"), AdvancementWorth.SHIPPED);
    }

    public int blocksFor(AdvancementFacts advancement) {
        Objects.requireNonNull(advancement, "advancement must not be null");
        String key = advancement.key();
        for (String prefix : ignored) {
            if (key.startsWith(prefix)) {
                return 0;
            }
        }
        Integer own = worth.get(key);
        if (own != null) {
            return own;
        }
        if (advancement.recipe()) {
            return scoring.recipes();
        }
        if (advancement.depth() == 0) {
            return scoring.root();
        }
        if (!advancement.shown()) {
            return scoring.hidden();
        }
        return scoring.byDepth() ? blocksPerAdvancement * advancement.depth() : blocksPerAdvancement;
    }

    public int radius(long blocks) {
        return (int) Math.min(maxRadius, startRadius + Math.max(0, blocks));
    }
}
