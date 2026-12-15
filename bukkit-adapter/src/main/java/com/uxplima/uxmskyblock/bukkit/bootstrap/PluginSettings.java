package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

import com.uxplima.uxmlib.config.ConfigBackups;
import com.uxplima.uxmlib.config.HoconConfig;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

public final class PluginSettings {

    public static final String BASELINE_DIRECTORY = ".defaults";

    private PluginSettings() {}

    public static boolean bringUpToDate(Path dataDir, Path file, String resource, ClassLoader resources) {
        Objects.requireNonNull(dataDir, "dataDir");
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(resource, "resource");
        Objects.requireNonNull(resources, "resources");
        byte[] shippedBytes = readResource(resource, resources);
        if (shippedBytes == null || !Files.isRegularFile(file)) {
            return false;
        }
        Path baselineFile = dataDir.resolve(BASELINE_DIRECTORY).resolve(resource);
        byte[] baselineBytes = Files.isRegularFile(baselineFile) ? readFile(baselineFile) : null;
        if (baselineBytes != null && Arrays.equals(readFile(file), baselineBytes)) {
            if (Arrays.equals(baselineBytes, shippedBytes)) {
                return false;
            }
            keepAsItWas(file);
            write(file, shippedBytes);
            remember(baselineFile, shippedBytes);
            return true;
        }
        CommentedConfigurationNode shipped = parse(shippedBytes, resource);
        CommentedConfigurationNode baseline =
                baselineBytes == null ? null : parse(baselineBytes, baselineFile.toString());

        HoconConfig live = HoconConfig.load(file);
        boolean upgraded = baseline != null && upgradeUntouched(shipped, baseline, live.root());
        if (upgraded) {
            keepAsItWas(file);
        }
        boolean merged = live.mergeDefaults(kept(shipped, baseline, live.root()));
        if (upgraded && !merged) {
            live.save();
        }
        remember(baselineFile, shippedBytes);
        return upgraded || merged;
    }

    private static boolean upgradeUntouched(
            ConfigurationNode shipped, ConfigurationNode baseline, ConfigurationNode live) {
        boolean changed = false;
        for (Map.Entry<Object, ? extends ConfigurationNode> child :
                baseline.childrenMap().entrySet()) {
            Object key = child.getKey();
            ConfigurationNode was = child.getValue();
            ConfigurationNode now = shipped.node(key);
            ConfigurationNode theirs = live.node(key);
            if (theirs.virtual()) {
                continue;
            }
            if (was.isMap() && theirs.isMap() && now.isMap()) {
                changed |= upgradeUntouched(now, was, theirs);
            } else if (Objects.equals(theirs.raw(), was.raw()) && !Objects.equals(now.raw(), was.raw())) {
                if (now.virtual()) {
                    live.removeChild(key);
                } else {
                    theirs.from(now);
                }
                changed = true;
            }
        }
        return changed;
    }

    private static void keepAsItWas(Path file) {
        ConfigBackups.keep(file);
    }

    private static void write(Path file, byte[] bytes) {
        try {
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(temporary, bytes);
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException unwritable) {
            throw new IllegalStateException("Could not write " + file, unwritable);
        }
    }

    private static CommentedConfigurationNode kept(
            ConfigurationNode shipped, @Nullable ConfigurationNode baseline, ConfigurationNode live) {
        CommentedConfigurationNode kept = CommentedConfigurationNode.root();
        for (Map.Entry<Object, ? extends ConfigurationNode> child :
                shipped.childrenMap().entrySet()) {
            Object key = child.getKey();
            ConfigurationNode was = baseline == null ? null : baseline.node(key);
            ConfigurationNode liveChild = live.node(key);
            boolean shippedBefore = was != null && !was.virtual();
            if (shippedBefore && liveChild.virtual()) {
                continue;
            }
            if (was != null && shippedBefore && child.getValue().isMap() && was.isMap() && liveChild.isMap()) {
                kept.node(key).from(kept(child.getValue(), was, liveChild));
            } else {
                kept.node(key).from(child.getValue());
            }
        }
        return kept;
    }

    private static byte @Nullable [] readResource(String resource, ClassLoader resources) {
        try (InputStream in = resources.getResourceAsStream(resource)) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException unreadable) {
            throw new IllegalStateException("The shipped " + resource + " could not be read", unreadable);
        }
    }

    private static byte[] readFile(Path file) {
        try {
            return Files.readAllBytes(file);
        } catch (IOException unreadable) {
            throw new IllegalStateException("Could not read " + file, unreadable);
        }
    }

    private static CommentedConfigurationNode parse(byte[] bytes, String name) {
        try (Reader reader = new InputStreamReader(new java.io.ByteArrayInputStream(bytes), StandardCharsets.UTF_8)) {
            return HoconConfigurationLoader.builder()
                    .source(() -> new java.io.BufferedReader(reader))
                    .build()
                    .load();
        } catch (IOException malformed) {
            throw new IllegalStateException("Could not parse " + name, malformed);
        }
    }

    private static void remember(Path baselineFile, byte[] shipped) {
        try {
            Files.createDirectories(Objects.requireNonNull(baselineFile.getParent()));
            Path temporary = baselineFile.resolveSibling(baselineFile.getFileName() + ".tmp");
            Files.write(temporary, shipped);
            Files.move(temporary, baselineFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException unwritable) {
            throw new IllegalStateException("Could not keep the shipped copy at " + baselineFile, unwritable);
        }
    }
}
