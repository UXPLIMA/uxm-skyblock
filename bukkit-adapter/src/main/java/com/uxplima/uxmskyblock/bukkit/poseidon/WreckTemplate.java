package com.uxplima.uxmskyblock.bukkit.poseidon;

import java.util.List;
import java.util.Objects;

import org.bukkit.block.data.BlockData;

import org.jspecify.annotations.Nullable;

public record WreckTemplate(int sizeX, int sizeZ, List<Piece> pieces) {

    public record Piece(
            int x, int y, int z, BlockData data, @Nullable String marker) {

        public Piece {
            Objects.requireNonNull(data, "data must not be null");
        }
    }

    public WreckTemplate {
        pieces = List.copyOf(pieces);
    }
}
