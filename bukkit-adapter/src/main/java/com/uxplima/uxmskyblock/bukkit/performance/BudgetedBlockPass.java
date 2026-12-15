package com.uxplima.uxmskyblock.bukkit.performance;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntSupplier;

import com.uxplima.uxmskyblock.core.application.scheduler.SchedulerPort;
import org.jspecify.annotations.Nullable;

public final class BudgetedBlockPass {

    @FunctionalInterface
    public interface BlockWork {
        boolean apply(int x, int y, int z);
    }

    private final @Nullable SchedulerPort scheduler;
    private final String worldName;
    private final int chunkX;
    private final int chunkZ;
    private final int endX;
    private final int startZ;
    private final int endZ;
    private final int minY;
    private final int maxY;
    private final IntSupplier budget;
    private final BlockWork work;
    private final CompletableFuture<Void> done = new CompletableFuture<>();

    private int x;
    private int z;
    private int y;
    private boolean inside;
    private boolean again;

    private BudgetedBlockPass(
            @Nullable SchedulerPort scheduler,
            String worldName,
            int chunkX,
            int chunkZ,
            int startX,
            int endX,
            int startZ,
            int endZ,
            int minY,
            int maxY,
            IntSupplier budget,
            BlockWork work) {
        this.scheduler = scheduler;
        this.worldName = Objects.requireNonNull(worldName, "worldName must not be null");
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.endX = endX;
        this.startZ = startZ;
        this.endZ = endZ;
        this.minY = minY;
        this.maxY = maxY;
        this.budget = Objects.requireNonNull(budget, "budget must not be null");
        this.work = Objects.requireNonNull(work, "work must not be null");
        this.x = startX;
        this.z = startZ;
        this.y = minY;
    }

    public static CompletableFuture<Void> over(
            @Nullable SchedulerPort scheduler,
            String worldName,
            int chunkX,
            int chunkZ,
            int startX,
            int endX,
            int startZ,
            int endZ,
            int minY,
            int maxY,
            IntSupplier budget,
            BlockWork work) {
        BudgetedBlockPass pass = new BudgetedBlockPass(
                scheduler, worldName, chunkX, chunkZ, startX, endX, startZ, endZ, minY, maxY, budget, work);
        pass.run();
        return pass.done;
    }

    private void run() {
        if (inside) {
            again = true;
            return;
        }
        inside = true;
        try {
            do {
                again = false;
                slice();
            } while (again);
        } finally {
            inside = false;
        }
    }

    private void slice() {
        SchedulerPort handBack = this.scheduler;
        int allowed = handBack == null ? Integer.MAX_VALUE : Math.max(1, budget.getAsInt());
        int written = 0;
        try {
            while (x <= endX) {
                while (z <= endZ) {
                    while (y < maxY) {
                        if (work.apply(x, y, z)) {
                            written++;
                        }
                        y++;
                        if (written >= allowed) {
                            java.util.Objects.requireNonNull(
                                            handBack,
                                            "a budget is only spent when there is a " + "region to hand back to")
                                    .onRegion(worldName, chunkX, chunkZ, this::run);
                            return;
                        }
                    }
                    y = minY;
                    z++;
                }
                z = startZ;
                x++;
            }
        } catch (Throwable t) {
            done.completeExceptionally(t);
            return;
        }
        done.complete(null);
    }
}
