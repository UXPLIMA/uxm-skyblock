package com.uxplima.uxmskyblock.bukkit.performance;

import java.util.Objects;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import org.bukkit.Bukkit;

public final class ServerTickRate implements DoubleSupplier {

    private static final double FULL = 20.0;

    private final Supplier<double[]> read;
    private volatile double last = FULL;

    public ServerTickRate() {
        this(Bukkit::getTPS);
    }

    ServerTickRate(Supplier<double[]> read) {
        this.read = Objects.requireNonNull(read, "read must not be null");
    }

    @Override
    public double getAsDouble() {
        try {
            double[] tps = read.get();
            if (tps != null && tps.length > 0) {
                last = tps[0];
            }
        } catch (UnsupportedOperationException offEveryRegion) {
            // ignored
        }
        return last;
    }
}
