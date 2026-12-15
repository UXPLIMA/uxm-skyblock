package com.uxplima.uxmskyblock.bukkit.config;

import java.util.Locale;
import java.util.logging.Logger;

import org.spongepowered.configurate.ConfigurationNode;

public record BoxedLand(boolean template, int x, int z, int ahead) {

    public static final BoxedLand SHIPPED = new BoxedLand(true, 1_000_000, 1_000_000, 16);

    private static final int REACH = 29_000_000;

    private static final Logger LOGGER = Logger.getLogger(BoxedLand.class.getName());

    public BoxedLand {
        if (Math.abs(x) > REACH || Math.abs(z) > REACH) {
            throw new IllegalArgumentException(
                    "the template lies inside the world, within " + REACH + ": " + x + ", " + z);
        }
        if (ahead < 0 || ahead > 128) {
            throw new IllegalArgumentException("the land is copied from 0 to 128 blocks ahead of the box: " + ahead);
        }
    }

    public int rings(int radius) {
        return Math.ceilDiv(radius + ahead, 16);
    }

    static BoxedLand read(ConfigurationNode node) {
        if (node.virtual()) {
            return SHIPPED;
        }
        String from = node.node("from").getString("template").strip().toLowerCase(Locale.ROOT);
        try {
            if (!from.equals("template") && !from.equals("world")) {
                throw new IllegalArgumentException("from is template or world, not " + from);
            }
            return new BoxedLand(
                    from.equals("template"),
                    node.node("template", "x").getInt(SHIPPED.x()),
                    node.node("template", "z").getInt(SHIPPED.z()),
                    node.node("ahead").getInt(SHIPPED.ahead()));
        } catch (IllegalArgumentException e) {
            LOGGER.warning(() -> "modules/boxed.conf land: " + e.getMessage() + ". The shipped land is used.");
            return SHIPPED;
        }
    }
}
