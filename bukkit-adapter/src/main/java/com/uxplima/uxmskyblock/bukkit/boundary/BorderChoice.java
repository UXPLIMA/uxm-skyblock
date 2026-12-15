package com.uxplima.uxmskyblock.bukkit.boundary;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

public final class BorderChoice {

    static final NamespacedKey HIDDEN = new NamespacedKey("uxmskyblock", "border_hidden");

    static final NamespacedKey COLOUR = new NamespacedKey("uxmskyblock", "border_colour");

    private BorderChoice() {}

    public static boolean hidden(Player player) {
        return player.getPersistentDataContainer().has(HIDDEN, PersistentDataType.BYTE);
    }

    public static void keep(Player player, boolean shown) {
        if (shown) {
            player.getPersistentDataContainer().remove(HIDDEN);
        } else {
            player.getPersistentDataContainer().set(HIDDEN, PersistentDataType.BYTE, (byte) 1);
        }
    }

    public static BorderColour colour(Player player) {
        String id = player.getPersistentDataContainer().get(COLOUR, PersistentDataType.STRING);
        return id == null ? BorderColour.BLUE : BorderColour.of(id).orElse(BorderColour.BLUE);
    }

    public static void keep(Player player, BorderColour colour) {
        player.getPersistentDataContainer().set(COLOUR, PersistentDataType.STRING, colour.id());
    }
}
