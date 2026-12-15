package com.uxplima.uxmskyblock.core.application.chat;

import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;

@FunctionalInterface
public interface IslandOnlineMemberProvider {

    Set<ProfileId> onlineAmong(Set<ProfileId> candidates);
}
