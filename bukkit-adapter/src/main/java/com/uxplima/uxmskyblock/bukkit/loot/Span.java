package com.uxplima.uxmskyblock.bukkit.loot;

import java.util.Random;

public record Span(int min, int max) {

    public Span {
        if (min < 0 || max < min) {
            throw new IllegalArgumentException("a span runs from a number to one no smaller: " + min + "-" + max);
        }
    }

    public static Span of(int exactly) {
        return new Span(exactly, exactly);
    }

    public static Span parse(String written) {
        String text = written.strip();
        int dash = text.indexOf('-', 1);
        try {
            if (dash < 0) {
                return of(Integer.parseInt(text));
            }
            return new Span(
                    Integer.parseInt(text.substring(0, dash).strip()),
                    Integer.parseInt(text.substring(dash + 1).strip()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + written + "' is not a number or a span like 2-4", e);
        }
    }

    public int pick(Random random) {
        return min == max ? min : min + random.nextInt(max - min + 1);
    }
}
