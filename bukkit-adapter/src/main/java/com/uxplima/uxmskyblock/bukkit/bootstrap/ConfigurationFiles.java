package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.bukkit.plugin.java.JavaPlugin;

import com.uxplima.uxmskyblock.bukkit.config.OneBlockPhaseFiles;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

final class ConfigurationFiles {

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(ConfigurationFiles.class.getName());

    private ConfigurationFiles() {}

    static <T> T loadConfig(
            JavaPlugin plugin,
            Path dataDir,
            String configName,
            ConfigurationLoader.ConfigParser<T> parser,
            T defaultVal) {
        Path moduleFile = dataDir.resolve("modules").resolve(configName);
        Path rootFile = dataDir.resolve(configName);

        Path targetFile;
        if (Files.exists(moduleFile)) {
            targetFile = moduleFile;
        } else if (Files.exists(rootFile)) {
            targetFile = rootFile;
        } else {
            unpackResource(plugin, "modules/" + configName, moduleFile);
            if (!Files.exists(moduleFile)) {
                unpackResource(plugin, configName, moduleFile);
            }
            targetFile = moduleFile;
        }
        if (!bringUpToDate(plugin, dataDir, targetFile, "modules/" + configName)) {
            bringUpToDate(plugin, dataDir, targetFile, configName);
        }

        if (Files.exists(targetFile)) {
            try {
                CommentedConfigurationNode node = HoconConfigurationLoader.builder()
                        .path(targetFile)
                        .build()
                        .load();
                return parser.parse(node);
            } catch (Exception e) {
                throw new IllegalStateException("Failed to parse configuration from " + targetFile, e);
            }
        }
        return defaultVal;
    }

    static boolean bringUpToDate(JavaPlugin plugin, Path dataDir, Path file, String resource) {
        try {
            if (PluginSettings.bringUpToDate(
                    dataDir, file, resource, plugin.getClass().getClassLoader())) {
                LOGGER.info("Added what this release brings to " + dataDir.relativize(file)
                        + ". The file as it was is beside it as " + file.getFileName() + ".bak.");
                return true;
            }
        } catch (RuntimeException failed) {
            LOGGER.warning("Could not bring " + file + " up to date with this release: " + failed.getMessage()
                    + ". It loads as it is.");
        }
        return false;
    }

    static void unpackResource(JavaPlugin plugin, String resourcePath, Path targetPath) {
        if (Files.exists(targetPath)) {
            return;
        }
        try {
            if (targetPath.getParent() != null) {
                Files.createDirectories(targetPath.getParent());
            }
            try (InputStream in = plugin.getResource(resourcePath)) {
                if (in != null) {
                    Files.copy(in, targetPath);
                }
            }
        } catch (Exception e) {
            LOGGER.warning("Could not write the shipped default " + resourcePath + " to " + targetPath + ": "
                    + e.getMessage() + ". The subsystem will use its built in defaults instead.");
        }
    }

    static @Nullable CommentedConfigurationNode loadHocon(Path file) {
        if (!Files.exists(file)) {
            return null;
        }
        try {
            return HoconConfigurationLoader.builder().path(file).build().load();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load configuration file: " + file, e);
        }
    }

    static void oneBlockPhaseFiles(JavaPlugin plugin, Path dataDir, Path phasesFolder) {
        for (Path file :
                List.of(dataDir.resolve("modules").resolve("oneblock.conf"), dataDir.resolve("oneblock.conf"))) {
            if (!Files.exists(file)) {
                continue;
            }
            try {
                OneBlockPhaseFiles.moveIntoFiles(file, phasesFolder);
            } catch (java.io.IOException | RuntimeException e) {
                LOGGER.warning("The OneBlock phases written in " + file + " could not be moved into files ("
                        + e.getMessage() + "). They are read from the list as they stand.");
            }
        }
        for (String phase : OneBlockPhaseFiles.SHIPPED) {
            unpackResource(plugin, "oneblock/phases/" + phase + ".conf", phasesFolder.resolve(phase + ".conf"));
        }
    }
}
