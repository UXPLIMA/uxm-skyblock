package com.uxplima.uxmskyblock.bukkit.bootstrap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import com.uxplima.uxmskyblock.bukkit.i18n.MessageProvider;
import com.uxplima.uxmskyblock.bukkit.i18n.ThemeSource;
import com.uxplima.uxmskyblock.bukkit.menu.SkyblockMenuEngine;
import org.jspecify.annotations.Nullable;

public final class SkyblockReloader {

    public record ReloadReport(int catalogues, int menus, List<String> failures) {

        public ReloadReport {
            Objects.requireNonNull(failures, "failures must not be null");
            failures = List.copyOf(failures);
        }

        public boolean clean() {
            return failures.isEmpty();
        }
    }

    private final MessageProvider messageProvider;
    private final Path dataDir;
    private final @Nullable SkyblockMenuEngine menuEngine;
    private final List<Rereads> modes;

    @FunctionalInterface
    public interface Rereads {
        List<String> reread(Path dataDir);
    }

    public SkyblockReloader(MessageProvider messageProvider, Path dataDir, @Nullable SkyblockMenuEngine menuEngine) {
        this(messageProvider, dataDir, menuEngine, List.of());
    }

    public SkyblockReloader(
            MessageProvider messageProvider,
            Path dataDir,
            @Nullable SkyblockMenuEngine menuEngine,
            List<Rereads> modes) {
        this.messageProvider = Objects.requireNonNull(messageProvider, "messageProvider must not be null");
        this.dataDir = Objects.requireNonNull(dataDir, "dataDir must not be null");
        this.menuEngine = menuEngine;
        this.modes = List.copyOf(modes);
    }

    public ReloadReport reload() {
        List<String> failures = new ArrayList<>();
        int catalogues = reloadCatalogues(failures);
        int menus = reloadMenus();
        for (Rereads mode : modes) {
            try {
                failures.addAll(mode.reread(dataDir));
            } catch (RuntimeException e) {
                failures.add(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
            }
        }
        return new ReloadReport(catalogues, menus, failures);
    }

    private int reloadCatalogues(List<String> failures) {
        messageProvider.styler().reload(ThemeSource.load(dataDir));
        messageProvider.loadBundledDefaults(SkyblockReloader.class.getClassLoader());

        Path messagesDir = dataDir.resolve("messages");
        if (!Files.isDirectory(messagesDir)) {
            return 0;
        }
        int read = 0;
        try (Stream<Path> files = Files.list(messagesDir)) {
            for (Path file : files.sorted().toList()) {
                String name = file.getFileName().toString();
                if (!name.startsWith("messages_") || !name.endsWith(".conf")) {
                    continue;
                }
                String locale = name.substring("messages_".length(), name.length() - ".conf".length());
                try {
                    messageProvider.loadFromFile(locale, file);
                    read++;
                } catch (IOException | RuntimeException e) {
                    failures.add(name + ": " + e.getMessage());
                }
            }
        } catch (IOException e) {
            failures.add("messages: " + e.getMessage());
        }
        return read;
    }

    private int reloadMenus() {
        if (menuEngine == null) {
            return 0;
        }
        menuEngine.reloadSounds();
        menuEngine.loadSpecs();
        return menuEngine.loadedSpecs().size();
    }
}
