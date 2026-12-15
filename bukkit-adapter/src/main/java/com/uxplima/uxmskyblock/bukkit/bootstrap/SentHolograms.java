package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.util.Objects;

import org.bukkit.plugin.java.JavaPlugin;

import com.uxplima.uxmlib.packet.display.HologramPackets;
import com.uxplima.uxmlib.packet.display.PacketHologramClicks;
import com.uxplima.uxmlib.packet.display.ServerHologramPackets;
import com.uxplima.uxmlib.scheduler.PaperScheduler;
import com.uxplima.uxmlib.scheduler.Scheduler;

record SentHolograms(Scheduler regions, HologramPackets packets, PacketHologramClicks clicks) {

    SentHolograms {
        Objects.requireNonNull(regions, "regions must not be null");
        Objects.requireNonNull(packets, "packets must not be null");
        Objects.requireNonNull(clicks, "clicks must not be null");
    }

    static SentHolograms of(JavaPlugin plugin) {
        Scheduler regions = new PaperScheduler(plugin);
        return new SentHolograms(regions, ServerHologramPackets.orNone(plugin), new PacketHologramClicks(regions));
    }
}
