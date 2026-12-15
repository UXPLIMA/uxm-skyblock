package com.uxplima.uxmskyblock.core.domain.inventory;

import java.util.List;

public record CarriedParts(
        boolean inventory,
        boolean enderChest,
        boolean experience,
        boolean health,
        boolean hunger,
        boolean effects,
        boolean advancements) {

    public static final CarriedParts ALL = new CarriedParts(true, true, true, true, true, true, true);

    @SuppressWarnings("NullAway")
    public ProfileInventoryRecord arriving(ProfileInventoryRecord leaving, CarriedState coming, long version) {
        return new ProfileInventoryRecord(
                leaving.profileId(),
                version,
                inventory ? coming.inventoryNbt() : leaving.inventoryNbt(),
                enderChest ? coming.enderchestNbt() : leaving.enderchestNbt(),
                experience ? coming.experiencePoints() : leaving.experiencePoints(),
                health ? coming.health() : leaving.health(),
                hunger ? coming.foodLevel() : leaving.foodLevel(),
                hunger ? coming.saturation() : leaving.saturation(),
                effects ? coming.effectsNbt() : leaving.activePotionEffectsNbt(),
                leaving.logoutWorld(),
                leaving.logoutX(),
                leaving.logoutY(),
                leaving.logoutZ(),
                leaving.gamemode(),
                leaving.flightAllowed());
    }

    public List<String> advancementsArriving(List<String> leaving, CarriedState coming) {
        return advancements ? coming.advancements() : List.copyOf(leaving);
    }
}
