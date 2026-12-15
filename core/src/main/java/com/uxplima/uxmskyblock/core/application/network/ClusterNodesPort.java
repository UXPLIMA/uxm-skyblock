package com.uxplima.uxmskyblock.core.application.network;

import java.time.Duration;
import java.util.List;

import com.uxplima.uxmskyblock.core.domain.network.NodeHealth;

public interface ClusterNodesPort {

    void publish(NodeHealth health, String worldName);

    List<NodeHealth> serving(String worldName, Duration window);
}
