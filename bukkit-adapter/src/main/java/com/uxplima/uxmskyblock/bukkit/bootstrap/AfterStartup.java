package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.Plugin;

final class AfterStartup implements Listener {

    private final Runnable work;
    private final AtomicBoolean ran = new AtomicBoolean();

    private AfterStartup(Runnable work) {
        this.work = work;
    }

    static void run(Plugin plugin, Runnable work) {
        Objects.requireNonNull(plugin, "plugin must not be null");
        Objects.requireNonNull(work, "work must not be null");
        if (!plugin.getServer().getWorlds().isEmpty()) {
            work.run();
            return;
        }
        plugin.getServer().getPluginManager().registerEvents(new AfterStartup(work), plugin);
    }

    @EventHandler
    public void onServerLoad(ServerLoadEvent event) {
        if (ran.compareAndSet(false, true)) {
            HandlerList.unregisterAll(this);
            work.run();
        }
    }
}
