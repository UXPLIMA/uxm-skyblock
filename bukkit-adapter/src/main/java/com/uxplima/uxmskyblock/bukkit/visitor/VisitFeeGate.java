package com.uxplima.uxmskyblock.bukkit.visitor;

import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.core.domain.identity.IslandId;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;
import org.jspecify.annotations.Nullable;

public interface VisitFeeGate {

    long owed(IslandId island, Player visitor, @Nullable ProfileId profile);

    boolean agreed(Player visitor, IslandId island, long owed);

    void ask(Player visitor, IslandId island, long owed, String confirmLine);

    void pay(Player visitor, IslandId island, long owed, Runnable then);
}
