package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.util.Objects;

import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.java.JavaPlugin;

import com.uxplima.uxmlib.content.ContentHooks;
import com.uxplima.uxmlib.content.Operands;
import com.uxplima.uxmskyblock.bukkit.world.IslandWorldCheck;
import com.uxplima.uxmskyblock.bukkit.world.VoidIslandGenerator;
import org.jspecify.annotations.Nullable;

public class UxMSkyblockPlugin extends JavaPlugin {

    private static final int METRICS_ID = 34261;

    private @Nullable SkyblockBootstrap bootstrap;

    private volatile boolean serverIsUp;

    @Override
    public void onEnable() {
        this.bootstrap = SkyblockBootstrap.createDefault(this);
        this.bootstrap.enable();
        AfterStartup.run(this, this::whenServerIsUp);
        getLogger().info("UXPLIMA Skyblock initialized successfully.");
        new org.bstats.bukkit.Metrics(this, METRICS_ID);
    }

    private void whenServerIsUp() {
        Operands.readingSkills(ContentHooks.skillLevels(getServer()));
        SkyblockBootstrap booted = bootstrap();
        booted.whenServerIsUp();
        String islandWorld = booted.nodeConfiguration().worldName();
        IslandWorldCheck.warningFor(islandWorld, getServer().getWorld(islandWorld), getName())
                .ifPresent(getLogger()::warning);
        this.serverIsUp = true;
    }

    public boolean serverIsUp() {
        return serverIsUp;
    }

    @Override
    public void onDisable() {
        if (this.bootstrap != null) {
            this.bootstrap.close();
        }
        Operands.forgetEverything();
        getLogger().info("UXPLIMA Skyblock disabled.");
    }

    @Override
    public @Nullable ChunkGenerator getDefaultWorldGenerator(String worldName, @Nullable String id) {
        if (id == null || id.isBlank() || VoidIslandGenerator.ID.equalsIgnoreCase(id.strip())) {
            return new VoidIslandGenerator();
        }
        getLogger()
                .warning("No island generator is called '" + id + "'. The world '" + worldName
                        + "' is made the server's usual way. Write generator: " + getName() + " for an empty world.");
        return null;
    }

    public SkyblockBootstrap bootstrap() {
        return Objects.requireNonNull(bootstrap, "Plugin has not been enabled yet");
    }
}
