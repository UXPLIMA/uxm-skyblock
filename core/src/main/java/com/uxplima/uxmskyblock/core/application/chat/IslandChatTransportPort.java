package com.uxplima.uxmskyblock.core.application.chat;

import java.util.function.Consumer;

import com.uxplima.uxmskyblock.core.domain.chat.IslandChatFrame;

public interface IslandChatTransportPort {

    void publish(IslandChatFrame frame);

    void subscribe(Consumer<IslandChatFrame> consumer);
}
