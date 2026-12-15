package com.uxplima.uxmskyblock.bukkit.top;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import net.kyori.adventure.audience.Audience;

import org.jspecify.annotations.Nullable;

public interface TopPainter {

    record Shown(
            Function<Audience, Words> words,
            String ownerName,
            @Nullable UUID owner) {

        public Words in(Audience reader) {
            return words.apply(reader);
        }
    }

    record Words(String board, String island, String score) {}

    void paint(TopDisplay display, Optional<Shown> shown);

    void clear(TopDisplay display);
}
