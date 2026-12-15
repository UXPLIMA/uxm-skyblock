package com.uxplima.uxmskyblock.bukkit.i18n;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.uxplima.uxmlib.text.style.Theme;
import com.uxplima.uxmlib.text.style.ThemeFiles;
import org.spongepowered.configurate.CommentedConfigurationNode;
import org.spongepowered.configurate.ConfigurateException;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

public final class ThemeSource {

    private static final Logger LOGGER = Logger.getLogger(ThemeSource.class.getName());

    static final String SHARED_FOLDER = "uxmTheme";

    private static final String FILE = "theme.conf";

    private ThemeSource() {}

    public static Theme load(Path dataDir) {
        Objects.requireNonNull(dataDir, "dataDir must not be null");
        try {
            ConfigurationNode merged = read(ThemeFiles.own(dataDir));
            merged.mergeFrom(read(ThemeFiles.shared(dataDir, SHARED_FOLDER)));
            merged.mergeFrom(shippedNode());
            return Theme.from(merged);
        } catch (ConfigurateException | IllegalArgumentException unreadable) {
            LOGGER.log(Level.WARNING, unreadable, () -> "Cannot read theme.conf. The shipped palette is used.");
            return shipped();
        }
    }

    public static Theme shipped() {
        try {
            return Theme.from(shippedNode());
        } catch (ConfigurateException | IllegalArgumentException unreadable) {
            throw new IllegalStateException("The theme.conf this plugin ships cannot be read", unreadable);
        }
    }

    public static Theme shippedInOrdinaryLetters() {
        try {
            ConfigurationNode node = shippedNode();
            for (Object language :
                    java.util.List.copyOf(node.node("small-caps").childrenMap().keySet())) {
                node.node("small-caps", language).set(false);
            }
            return Theme.from(node);
        } catch (ConfigurateException | IllegalArgumentException unreadable) {
            throw new IllegalStateException("The theme.conf this plugin ships cannot be read", unreadable);
        }
    }

    private static ConfigurationNode shippedNode() throws ConfigurateException {
        try (InputStream shipped = ThemeSource.class.getClassLoader().getResourceAsStream(FILE)) {
            if (shipped == null) {
                return CommentedConfigurationNode.root();
            }
            String text = new String(shipped.readAllBytes(), StandardCharsets.UTF_8);
            return HoconConfigurationLoader.builder()
                    .source(() -> new BufferedReader(new StringReader(text)))
                    .build()
                    .load();
        } catch (IOException unreadable) {
            throw new ConfigurateException(unreadable);
        }
    }

    private static ConfigurationNode read(Path file) throws ConfigurateException {
        if (!Files.isRegularFile(file)) {
            return CommentedConfigurationNode.root();
        }
        return HoconConfigurationLoader.builder().path(file).build().load();
    }

    public static void saveShared(Path dataDir, ClassLoader resources) {
        Objects.requireNonNull(dataDir, "dataDir must not be null");
        Objects.requireNonNull(resources, "resources must not be null");
        Path shared = ThemeFiles.shared(dataDir, SHARED_FOLDER);
        if (Files.isRegularFile(shared)) {
            return;
        }
        try (InputStream shipped = resources.getResourceAsStream(FILE)) {
            if (shipped == null) {
                return;
            }
            Path folder = shared.getParent();
            if (folder != null) {
                Files.createDirectories(folder);
            }
            Files.copy(shipped, shared);
        } catch (IOException unwritable) {
            LOGGER.log(
                    Level.WARNING,
                    unwritable,
                    () -> "Cannot write the theme to " + shared + ". The shipped palette is used.");
        }
    }
}
