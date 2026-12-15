package com.uxplima.uxmskyblock.core.domain.inventory;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

@SuppressWarnings({"ArrayRecordComponent", "NullAway", "NullablePrimitiveArray"})
public record CarriedState(
        byte[] inventoryNbt,
        byte[] enderchestNbt,
        int experiencePoints,
        double health,
        int foodLevel,
        float saturation,
        byte @Nullable [] effectsNbt,
        List<String> advancements) {

    public static final CarriedState FRESH =
            new CarriedState(new byte[0], new byte[0], 0, 20.0, 20, 5.0f, null, List.of());

    public CarriedState {
        Objects.requireNonNull(inventoryNbt, "inventoryNbt");
        Objects.requireNonNull(enderchestNbt, "enderchestNbt");
        inventoryNbt = inventoryNbt.clone();
        enderchestNbt = enderchestNbt.clone();
        effectsNbt = effectsNbt == null ? null : effectsNbt.clone();
        advancements = List.copyOf(advancements);
    }

    public static CarriedState of(ProfileInventoryRecord carried, List<String> advancements) {
        return new CarriedState(
                carried.inventoryNbt(),
                carried.enderchestNbt(),
                carried.experiencePoints(),
                carried.health(),
                carried.foodLevel(),
                carried.saturation(),
                carried.activePotionEffectsNbt(),
                advancements);
    }

    @Override
    public byte[] inventoryNbt() {
        return inventoryNbt.clone();
    }

    @Override
    public byte[] enderchestNbt() {
        return enderchestNbt.clone();
    }

    @Override
    public byte @Nullable [] effectsNbt() {
        return effectsNbt == null ? null : effectsNbt.clone();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof CarriedState that
                && experiencePoints == that.experiencePoints
                && Double.compare(health, that.health) == 0
                && foodLevel == that.foodLevel
                && Float.compare(saturation, that.saturation) == 0
                && Arrays.equals(inventoryNbt, that.inventoryNbt)
                && Arrays.equals(enderchestNbt, that.enderchestNbt)
                && Arrays.equals(effectsNbt, that.effectsNbt)
                && advancements.equals(that.advancements);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(experiencePoints, health, foodLevel, saturation, advancements);
        result = 31 * result + Arrays.hashCode(inventoryNbt);
        result = 31 * result + Arrays.hashCode(enderchestNbt);
        return 31 * result + Arrays.hashCode(effectsNbt);
    }

    @Override
    public String toString() {
        return "CarriedState[" + inventoryNbt.length + " bytes carried, " + experiencePoints + " experience, "
                + advancements.size() + " advancements]";
    }
}
