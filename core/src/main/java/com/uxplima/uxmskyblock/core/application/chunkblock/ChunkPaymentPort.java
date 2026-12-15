package com.uxplima.uxmskyblock.core.application.chunkblock;

import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkPayments;
import com.uxplima.uxmskyblock.core.domain.chunkblock.ChunkPos;
import com.uxplima.uxmskyblock.core.domain.identity.IslandId;

public interface ChunkPaymentPort {

    ChunkPayments find(IslandId islandId, ChunkPos chunk);

    void add(IslandId islandId, ChunkPos chunk, String key, long amount);

    void clear(IslandId islandId, ChunkPos chunk);

    long points(IslandId islandId);

    void addPoints(IslandId islandId, long amount);

    boolean spendPoints(IslandId islandId, long amount);

    default java.util.Optional<com.uxplima.uxmskyblock.core.domain.bank.BankTransactionOutcome> chargeIslandAndRecord(
            ChunkIslandCharge charge) {
        return java.util.Optional.empty();
    }
}
