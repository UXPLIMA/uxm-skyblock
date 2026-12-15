package com.uxplima.uxmskyblock.core.application.chat;

import java.util.Set;

import com.uxplima.uxmskyblock.core.domain.chat.IslandChatFrame;
import com.uxplima.uxmskyblock.core.domain.identity.ProfileId;

public interface IslandChatDeliveryPort {

    void deliverToMembers(Set<ProfileId> recipients, IslandChatFrame frame);

    void deliverToSpies(Set<ProfileId> spies, IslandChatFrame frame, String islandName);
}
