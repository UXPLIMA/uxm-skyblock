package com.uxplima.uxmskyblock.bukkit.schematic;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.bukkit.Location;
import org.bukkit.World;

import com.uxplima.uxmlib.schematic.Schematic;
import com.uxplima.uxmlib.schematic.Vec3i;
import com.uxplima.uxmlib.schematic.format.SpongeSchematicReader;
import com.uxplima.uxmlib.schematic.format.SpongeSchematicWriter;
import com.uxplima.uxmlib.schematic.paper.CaptureOptions;
import com.uxplima.uxmlib.schematic.paper.PasteOptions;
import com.uxplima.uxmlib.schematic.paper.PasteReport;
import com.uxplima.uxmlib.schematic.paper.Rotation;

public final class IslandSchematics {

    public static final String FOLDER = "schematics";

    public static final String EXTENSION = ".schem";

    private static final Pattern NAME = Pattern.compile("[a-z0-9_-]{1,48}");

    private final Path dataFolder;
    private final Path folder;
    private final Executor io;
    private final Paste paster;
    private final Capture capture;
    private final PasteOptions options;
    private final SpongeSchematicReader reader = SpongeSchematicReader.withDefaults();
    private final Map<Path, Read> read = new ConcurrentHashMap<>();

    private record Read(long modified, long size, Schematic schematic) {}

    @FunctionalInterface
    public interface Paste {
        CompletableFuture<PasteReport> paste(Schematic schematic, Location at, PasteOptions options);
    }

    @FunctionalInterface
    public interface Capture {
        CompletableFuture<Schematic> capture(
                World world, Vec3i corner, Vec3i otherCorner, Vec3i origin, CaptureOptions options);
    }

    public IslandSchematics(Path dataFolder, Executor io, Paste paster, Capture capture, PasteOptions options) {
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder must not be null")
                .toAbsolutePath()
                .normalize();
        this.folder = this.dataFolder.resolve(FOLDER);
        this.io = Objects.requireNonNull(io, "io must not be null");
        this.paster = Objects.requireNonNull(paster, "paster must not be null");
        this.capture = Objects.requireNonNull(capture, "capture must not be null");
        this.options = Objects.requireNonNull(options, "options must not be null");
    }

    public static boolean isName(String name) {
        return NAME.matcher(name).matches();
    }

    public static String pathOf(String name) {
        return FOLDER + "/" + name + EXTENSION;
    }

    public CompletableFuture<Optional<Schematic>> read(String path) {
        return CompletableFuture.supplyAsync(() -> readNow(path), io);
    }

    public CompletableFuture<PasteReport> paste(Schematic schematic, Location at, Rotation rotation) {
        return paster.paste(schematic, at, options.withRotation(rotation));
    }

    public CompletableFuture<Schematic> save(
            String name, World world, Vec3i corner, Vec3i otherCorner, Vec3i origin, CaptureOptions captureOptions) {
        requireName(name);
        return capture.capture(world, corner, otherCorner, origin, captureOptions)
                .thenApplyAsync(
                        saved -> {
                            write(pathOf(name), saved);
                            return saved;
                        },
                        io);
    }

    public CompletableFuture<Boolean> writeIfMissing(String path, Schematic schematic) {
        return CompletableFuture.supplyAsync(
                () -> {
                    if (Files.exists(resolve(path))) {
                        return false;
                    }
                    write(path, schematic);
                    return true;
                },
                io);
    }

    public CompletableFuture<List<String>> list() {
        return CompletableFuture.supplyAsync(
                () -> {
                    if (!Files.isDirectory(folder)) {
                        return List.<String>of();
                    }
                    List<String> names = new ArrayList<>();
                    try (Stream<Path> files = Files.list(folder)) {
                        files.map(file -> file.getFileName().toString())
                                .filter(file -> file.endsWith(EXTENSION))
                                .map(file -> file.substring(0, file.length() - EXTENSION.length()))
                                .sorted()
                                .forEach(names::add);
                    } catch (IOException e) {
                        throw new UncheckedIOException("could not list " + folder, e);
                    }
                    return List.copyOf(names);
                },
                io);
    }

    Optional<Schematic> readNow(String path) {
        Path file = resolve(path);
        BasicFileAttributes attributes;
        try {
            attributes = Files.readAttributes(file, BasicFileAttributes.class);
        } catch (NoSuchFileException absent) {
            read.remove(file);
            return Optional.empty();
        } catch (IOException e) {
            throw new UncheckedIOException("could not look at " + path, e);
        }
        long modified = attributes.lastModifiedTime().toMillis();
        Read known = read.get(file);
        if (known != null && known.modified() == modified && known.size() == attributes.size()) {
            return Optional.of(known.schematic());
        }
        try (InputStream in = Files.newInputStream(file)) {
            Schematic schematic = reader.read(in);
            read.put(file, new Read(modified, attributes.size(), schematic));
            return Optional.of(schematic);
        } catch (IOException e) {
            throw new UncheckedIOException("could not read " + path + ": " + e.getMessage(), e);
        }
    }

    private void write(String path, Schematic schematic) {
        Path file = resolve(path);
        try {
            Files.createDirectories(file.getParent());
            Path written = file.resolveSibling("." + file.getFileName() + ".writing");
            try {
                try (OutputStream out = Files.newOutputStream(written)) {
                    SpongeSchematicWriter.write(schematic, out);
                }
                try {
                    Files.move(written, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException notOnThisDisk) {
                    Files.move(written, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(written);
            }
            read.remove(file);
        } catch (IOException e) {
            throw new UncheckedIOException("could not write " + path, e);
        }
    }

    private Path resolve(String path) {
        Objects.requireNonNull(path, "path must not be null");
        Path file = dataFolder.resolve(path).normalize();
        if (!file.startsWith(dataFolder) || file.equals(dataFolder)) {
            throw new IllegalArgumentException("'" + path + "' is not a file under the plugin's folder");
        }
        return file;
    }

    private static void requireName(String name) {
        if (!isName(name)) {
            throw new IllegalArgumentException("'" + name + "' is not a schematic name");
        }
    }

    public static Optional<String> nameOf(String text) {
        String name = text.trim().toLowerCase(Locale.ROOT);
        if (name.endsWith(EXTENSION)) {
            name = name.substring(0, name.length() - EXTENSION.length());
        }
        return isName(name) ? Optional.of(name) : Optional.empty();
    }
}
