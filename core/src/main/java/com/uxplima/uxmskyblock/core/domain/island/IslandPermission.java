package com.uxplima.uxmskyblock.core.domain.island;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public enum IslandPermission {
    BLOCK_BREAK,
    BLOCK_PLACE,
    BUCKET_USE,
    NATURAL_INTERACT,
    REDSTONE_INTERACT,

    CHEST_OPEN,
    FURNACE_USE,
    SHULKER_OPEN,
    BARREL_OPEN,
    ANVIL_USE,
    BEACON_MODIFY,

    SPAWNER_BREAK,
    SPAWNER_CHANGE_TYPE,
    SPAWNER_UPGRADE,
    CROP_TRAMPLE_BYPASS,
    ANIMAL_BREED,
    ANIMAL_KILL,

    BANK_DEPOSIT,
    BANK_WITHDRAW,
    SHOP_ACCESS,

    VAULT_VIEW,
    VAULT_DEPOSIT,
    VAULT_WITHDRAW,

    MEMBER_INVITE,
    MEMBER_KICK,
    MEMBER_PROMOTE,
    MEMBER_DEMOTE,
    SETTINGS_MODIFY,
    BIOME_CHANGE,
    BOX_MOVE,
    ISLAND_FLY,
    WARP_CREATE,
    WARP_DELETE,

    CHAT_VIEW,
    CHAT_SEND;

    public static final Set<IslandPermission> ALL_PERMISSIONS =
            Collections.unmodifiableSet(EnumSet.allOf(IslandPermission.class));
}
