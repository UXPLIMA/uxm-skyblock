package com.uxplima.uxmskyblock.bukkit.poseidon;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.block.data.BlockData;

import com.uxplima.uxmlib.schematic.Schematic;
import com.uxplima.uxmskyblock.bukkit.schematic.IslandSchematics;
import org.jspecify.annotations.Nullable;

public final class SchematicWreckTemplates implements WreckTemplates {

    private static final Logger LOGGER = Logger.getLogger(SchematicWreckTemplates.class.getName());

    public static final String PREFIX = "schematic:";

    private final WreckTemplates server;
    private final Function<String, @Nullable BlockData> parse;
    private final Map<String, WreckTemplate> read = new ConcurrentHashMap<>();

    public SchematicWreckTemplates(WreckTemplates server, Function<String, @Nullable BlockData> parse) {
        this.server = Objects.requireNonNull(server, "server must not be null");
        this.parse = Objects.requireNonNull(parse, "parse must not be null");
    }

    @Override
    public Optional<WreckTemplate> load(String key) {
        if (!key.startsWith(PREFIX)) {
            return server.load(key);
        }
        return Optional.ofNullable(read.get(key));
    }

    public static @Nullable BlockData parseQuietly(String state) {
        try {
            return org.bukkit.Bukkit.createBlockData(state);
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }

    public CompletableFuture<Integer> prime(IslandSchematics files, Collection<String> keys) {
        List<CompletableFuture<Boolean>> reads = new ArrayList<>();
        for (String key : keys.stream().distinct().toList()) {
            if (!key.startsWith(PREFIX)) {
                continue;
            }
            String name = key.substring(PREFIX.length());
            if (!IslandSchematics.isName(name)) {
                LOGGER.warning(() -> "modules/poseidon.conf names the template '" + key + "', which is no file name.");
                continue;
            }
            reads.add(files.read(IslandSchematics.pathOf(name)).handle((schematic, failure) -> {
                if (failure != null || schematic == null || schematic.isEmpty()) {
                    LOGGER.log(
                            Level.WARNING,
                            failure,
                            () -> "The template " + key + " has no file " + IslandSchematics.pathOf(name)
                                    + " that can be read. modules/poseidon.conf names it.");
                    return false;
                }
                read.put(key, template(schematic.get(), parse));
                return true;
            }));
        }
        return CompletableFuture.allOf(reads.toArray(CompletableFuture[]::new)).thenApply(done ->
                (int) reads.stream().filter(CompletableFuture::join).count());
    }

    static WreckTemplate template(Schematic schematic, Function<String, @Nullable BlockData> parse) {
        Map<String, Optional<BlockData>> known = new java.util.HashMap<>();
        List<WreckTemplate.Piece> pieces = new ArrayList<>();
        for (int y = 0; y < schematic.height(); y++) {
            for (int x = 0; x < schematic.width(); x++) {
                for (int z = 0; z < schematic.length(); z++) {
                    String state = schematic.blockAt(x, y, z);
                    if (Schematic.AIR.equals(state)) {
                        continue;
                    }
                    Optional<BlockData> data = known.computeIfAbsent(state, written -> {
                        BlockData parsed = parse.apply(written);
                        if (parsed == null) {
                            LOGGER.warning(() -> "A template holds the block " + written
                                    + ", which this server does not know. It lays nothing.");
                        }
                        return Optional.ofNullable(parsed);
                    });
                    if (data.isPresent()) {
                        pieces.add(new WreckTemplate.Piece(x, y, z, data.get(), null));
                    }
                }
            }
        }
        return new WreckTemplate(schematic.width(), schematic.length(), pieces);
    }
}
