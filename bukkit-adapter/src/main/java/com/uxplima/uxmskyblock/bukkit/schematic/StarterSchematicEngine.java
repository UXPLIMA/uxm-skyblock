package com.uxplima.uxmskyblock.bukkit.schematic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Location;
import org.bukkit.World;

import com.uxplima.uxmlib.schematic.paper.PasteReport;
import com.uxplima.uxmlib.schematic.paper.Rotation;
import com.uxplima.uxmskyblock.core.application.gamemode.CreationActionProvider;
import com.uxplima.uxmskyblock.core.application.gamemode.CreationActions;
import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import com.uxplima.uxmskyblock.core.domain.dimension.IslandDimensionType;
import com.uxplima.uxmskyblock.core.domain.preset.StarterPreset;
import org.jspecify.annotations.Nullable;

public final class StarterSchematicEngine {

    private static final Logger LOGGER = Logger.getLogger(StarterSchematicEngine.class.getName());

    static final int FEATURE_OFFSET = PlatformLayout.FEATURE_OFFSET;

    private final com.uxplima.uxmskyblock.core.application.performance.@Nullable AdaptiveBackpressureController
            backpressureController;

    private final @Nullable IslandSchematics schematics;
    private final @Nullable SchedulerPort scheduler;
    private final Function<IslandDimensionType, Optional<String>> dimensionSchematics;
    private final Set<String> warned = ConcurrentHashMap.newKeySet();

    private final CreationActions<IslandStart> actions = new CreationActions<>();

    public StarterSchematicEngine(
            com.uxplima.uxmskyblock.core.application.performance.@Nullable AdaptiveBackpressureController
                    backpressureController) {
        this(backpressureController, null, null, dimension -> Optional.empty());
    }

    public StarterSchematicEngine(
            com.uxplima.uxmskyblock.core.application.performance.@Nullable AdaptiveBackpressureController
                    backpressureController,
            @Nullable IslandSchematics schematics,
            @Nullable SchedulerPort scheduler,
            Function<IslandDimensionType, Optional<String>> dimensionSchematics) {
        this.backpressureController = backpressureController;
        this.schematics = schematics;
        this.scheduler = scheduler;
        this.dimensionSchematics = Objects.requireNonNull(dimensionSchematics, "dimensionSchematics must not be null");
        actions.register(new CreationActionProvider<>() {
            @Override
            public String actionId() {
                return StarterPreset.PLATFORM;
            }

            @Override
            public void apply(IslandStart start) {
                pastePreset(start.world(), start.centerX(), start.y(), start.centerZ(), start.preset());
            }

            @Override
            public CompletableFuture<Void> applyThen(IslandStart start) {
                return fromFile(start, Optional.of(start.preset().schematicPath()), () -> apply(start));
            }

            @Override
            public List<com.uxplima.uxmskyblock.core.application.gamemode.CreationReach> reach(IslandStart start) {
                return pasted(start);
            }
        });
        actions.register(new CreationActionProvider<>() {
            @Override
            public String actionId() {
                return com.uxplima.uxmskyblock.core.domain.preset.StartTemplateBundle.DIMENSION_PLATFORM;
            }

            @Override
            public void apply(IslandStart start) {
                pasteDimensionPlatform(
                        start.world(), start.centerX(), start.y(), start.centerZ(), dimensionOf(start.world()));
            }

            @Override
            public CompletableFuture<Void> applyThen(IslandStart start) {
                Optional<String> path = StarterSchematicEngine.this
                        .dimensionSchematics
                        .apply(dimensionOf(start.world()))
                        .flatMap(IslandSchematics::nameOf)
                        .map(IslandSchematics::pathOf);
                return fromFile(start, path, () -> apply(start));
            }

            @Override
            public List<com.uxplima.uxmskyblock.core.application.gamemode.CreationReach> reach(IslandStart start) {
                return pasted(start);
            }
        });
    }

    public StarterSchematicEngine() {
        this(null);
    }

    public CompletableFuture<Void> build(IslandStart start, List<String> actions) {
        return noted(start, actions, this.actions.runThen(actions, start, resume(start)));
    }

    public CreationActions<IslandStart> actions() {
        return actions;
    }

    public CompletableFuture<Void> start(IslandStart start) {
        List<String> names = start.preset().start();
        return noted(start, names, actions.runThen(names, start, resume(start)));
    }

    private volatile com.uxplima.uxmskyblock.core.application.recycle.@Nullable IslandFootprintPort footprints;

    private final Map<String, Integer> pastedReach = new java.util.concurrent.ConcurrentHashMap<>();

    public void useFootprints(com.uxplima.uxmskyblock.core.application.recycle.@Nullable IslandFootprintPort port) {
        this.footprints = port;
    }

    private CompletableFuture<Void> noted(IslandStart start, List<String> names, CompletableFuture<Void> built) {
        note(start, names);
        var unused = built.whenComplete((done, failure) -> note(start, names));
        return built;
    }

    private void note(IslandStart start, List<String> names) {
        com.uxplima.uxmskyblock.core.application.recycle.IslandFootprintPort port = this.footprints;
        if (port == null) {
            return;
        }
        List<com.uxplima.uxmskyblock.core.application.gamemode.CreationReach> reach = new ArrayList<>();
        reach.add(new com.uxplima.uxmskyblock.core.application.gamemode.CreationReach(
                start.world().getName(), 0));
        reach.addAll(actions.reachOf(names, start));
        Runnable write = () -> {
            for (var square : reach) {
                port.record(
                        start.islandId(),
                        new com.uxplima.uxmskyblock.core.domain.recycle.IslandFootprint(
                                square.world(), start.centerX(), start.centerZ(), square.radius()));
            }
        };
        SchedulerPort async = this.scheduler;
        if (async == null) {
            write.run();
        } else {
            async.async(write);
        }
    }

    private List<com.uxplima.uxmskyblock.core.application.gamemode.CreationReach> pasted(IslandStart start) {
        Integer radius =
                pastedReach.get(start.islandId().value() + "@" + start.world().getName());
        return radius == null
                ? List.of()
                : List.of(new com.uxplima.uxmskyblock.core.application.gamemode.CreationReach(
                        start.world().getName(), radius));
    }

    static int reachOf(com.uxplima.uxmlib.schematic.Schematic schematic) {
        int fromX = schematic.offset().x();
        int fromZ = schematic.offset().z();
        int toX = fromX + schematic.width() - 1;
        int toZ = fromZ + schematic.length() - 1;
        return Math.max(Math.max(Math.abs(fromX), Math.abs(toX)), Math.max(Math.abs(fromZ), Math.abs(toZ)));
    }

    public com.uxplima.uxmskyblock.core.application.performance.@Nullable AdaptiveBackpressureController
            backpressureController() {
        return backpressureController;
    }

    public CompletableFuture<List<String>> writeShippedPlatforms(
            List<StarterPreset> presets, Map<IslandDimensionType, String> dimensions, int dataVersion) {
        IslandSchematics files = schematics;
        if (files == null) {
            return CompletableFuture.completedFuture(List.of());
        }
        Map<String, PlatformLayout> wanted = new LinkedHashMap<>();
        for (StarterPreset preset : presets) {
            boolean laysPlatform =
                    preset.start().stream().anyMatch(action -> action.trim().equalsIgnoreCase(StarterPreset.PLATFORM));
            if (laysPlatform) {
                wanted.putIfAbsent(preset.schematicPath(), PlatformLayout.ofPreset(preset.id()));
            }
        }
        dimensions.forEach((dimension, name) -> IslandSchematics.nameOf(name)
                .ifPresent(valid ->
                        wanted.putIfAbsent(IslandSchematics.pathOf(valid), PlatformLayout.ofDimension(dimension))));
        List<CompletableFuture<Optional<String>>> writes = new ArrayList<>();
        wanted.forEach((path, layout) -> writes.add(files.writeIfMissing(path, layout.schematic(dataVersion))
                .thenApply(written -> written ? Optional.of(path) : Optional.<String>empty())));
        return CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new))
                .thenApply(done -> writes.stream()
                        .map(CompletableFuture::join)
                        .flatMap(Optional::stream)
                        .toList());
    }

    public static void afterBuilt(CompletableFuture<Void> built, Consumer<Throwable> failed, Runnable then) {
        if (built.isDone()) {
            try {
                built.join();
            } catch (CompletionException | java.util.concurrent.CancellationException failure) {
                failed.accept(failure);
            }
            then.run();
            return;
        }
        var unused = built.whenComplete((done, failure) -> {
            if (failure != null) {
                failed.accept(failure);
            }
            try {
                then.run();
            } catch (RuntimeException thrown) {
                LOGGER.log(Level.WARNING, "What follows a built island threw.", thrown);
            }
        });
    }

    public static int platformBelow(double spawnY) {
        return (int) Math.floor(spawnY) - 1;
    }

    public void pastePreset(World world, int centerX, int y, int centerZ, StarterPreset preset) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(preset, "preset");
        PlatformLayout.ofPreset(preset.id()).lay(world, centerX, y, centerZ);
    }

    public void pasteDimensionPlatform(
            World world, int centerX, int y, int centerZ, IslandDimensionType dimensionType) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(dimensionType, "dimensionType");
        PlatformLayout.ofDimension(dimensionType).lay(world, centerX, y, centerZ);
    }

    private CompletableFuture<Void> fromFile(IslandStart start, Optional<String> path, Runnable laid) {
        IslandSchematics files = schematics;
        if (files == null || path.isEmpty()) {
            laid.run();
            return CompletableFuture.completedFuture(null);
        }
        String file = path.get();
        Executor region = resume(start);
        Location at = new Location(start.world(), start.centerX(), start.y(), start.centerZ());
        return files.read(file)
                .thenCompose(found -> {
                    if (found.isEmpty()) {
                        return CompletableFuture.runAsync(laid, region);
                    }
                    pastedReach.merge(
                            start.islandId().value() + "@" + start.world().getName(), reachOf(found.get()), Math::max);
                    return files.paste(found.get(), at, Rotation.NONE).thenAccept(report -> noteChanges(file, report));
                })
                .exceptionallyCompose(failure -> {
                    if (warned.add("failed:" + file)) {
                        LOGGER.log(
                                Level.WARNING,
                                "The schematic " + file + " could not be pasted, so the shipped platform is laid: "
                                        + rootMessage(failure),
                                failure);
                    }
                    return CompletableFuture.runAsync(laid, region);
                });
    }

    private void noteChanges(String file, PasteReport report) {
        if (report.faithful() || !warned.add("changed:" + file)) {
            return;
        }
        LOGGER.warning(() -> "The schematic " + file + " was pasted with changes. Read as other blocks: "
                + report.statesChanged() + ". Unknown blocks, left out: " + report.statesUnknown()
                + ". Block entities with their defaults: " + report.blockEntitiesNotCarried()
                + ". Entities not made: " + report.entitiesRefused()
                + ". Blocks past the world's height: " + report.blocksOutsideWorld() + ".");
    }

    private static String rootMessage(Throwable failure) {
        Throwable cause = failure;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return String.valueOf(cause.getMessage());
    }

    private Executor resume(IslandStart start) {
        SchedulerPort port = scheduler;
        if (port == null) {
            return Runnable::run;
        }
        String world = start.world().getName();
        int chunkX = start.centerX() >> 4;
        int chunkZ = start.centerZ() >> 4;
        return task -> port.onRegion(world, chunkX, chunkZ, task);
    }

    private static IslandDimensionType dimensionOf(World world) {
        return switch (world.getEnvironment()) {
            case NETHER -> IslandDimensionType.NETHER;
            case THE_END -> IslandDimensionType.THE_END;
            default -> IslandDimensionType.OVERWORLD;
        };
    }
}
