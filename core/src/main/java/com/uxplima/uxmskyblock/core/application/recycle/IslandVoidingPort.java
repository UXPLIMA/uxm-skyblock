package com.uxplima.uxmskyblock.core.application.recycle;

import java.util.concurrent.CompletableFuture;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;

public interface IslandVoidingPort {

    CompletableFuture<Void> voidIslandChunks(IslandId islandId, String worldName, IslandBounds bounds);
}
