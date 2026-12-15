package com.uxplima.uxmskyblock.bukkit.mission;

import org.bukkit.entity.Player;

import com.uxplima.uxmskyblock.core.domain.mission.MissionTriggerType;

@FunctionalInterface
public interface ModeMissions {

    ModeMissions NONE = (player, trigger, target, amount) -> {};

    void counted(Player player, MissionTriggerType trigger, String target, long amount);
}
