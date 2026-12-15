package com.uxplima.uxmskyblock.bukkit.arrival;

@FunctionalInterface
public interface ArrivalGate {

    boolean refuses(Arrival arrival);
}
