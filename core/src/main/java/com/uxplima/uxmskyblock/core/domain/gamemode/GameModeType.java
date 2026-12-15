package com.uxplima.uxmskyblock.core.domain.gamemode;

public enum GameModeType {
    SKYBLOCK,
    SURVIVAL,
    ONEBLOCK,
    CHUNKBLOCK,
    ACID_ISLAND,
    CAVEBLOCK,
    SKYGRID,
    BOXED,
    POSEIDON,
    STRANGER_REALMS,
    PARKOUR,
    BRIX,
    TRADEWINDS;

    public boolean playedUnderwater() {
        return this == POSEIDON;
    }
}
