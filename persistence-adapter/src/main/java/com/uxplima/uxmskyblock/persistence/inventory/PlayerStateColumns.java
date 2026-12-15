package com.uxplima.uxmskyblock.persistence.inventory;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

import com.uxplima.uxmskyblock.core.domain.inventory.ProfileInventoryRecord;

public final class PlayerStateColumns {

    public static final String ASSIGNMENTS =
            "inventory_nbt = ?, enderchest_nbt = ?, experience_points = ?, health = ?, "
                    + "food_level = ?, saturation = ?, active_potion_effects_nbt = ?, logout_world = ?, logout_x = ?, "
                    + "logout_y = ?, logout_z = ?, gamemode = ?, flight_allowed = ?";

    private PlayerStateColumns() {}

    public static int bind(PreparedStatement ps, int first, ProfileInventoryRecord state) throws SQLException {
        int i = first;
        ps.setBytes(i++, state.inventoryNbt());
        ps.setBytes(i++, state.enderchestNbt());
        ps.setInt(i++, state.experiencePoints());
        ps.setDouble(i++, state.health());
        ps.setInt(i++, state.foodLevel());
        ps.setFloat(i++, state.saturation());
        byte[] effects = state.activePotionEffectsNbt();
        if (effects != null) {
            ps.setBytes(i++, effects);
        } else {
            ps.setNull(i++, Types.BINARY);
        }
        String world = state.logoutWorld();
        if (world != null) {
            ps.setString(i++, world);
        } else {
            ps.setNull(i++, Types.VARCHAR);
        }
        i = coordinate(ps, i, state.logoutX());
        i = coordinate(ps, i, state.logoutY());
        i = coordinate(ps, i, state.logoutZ());
        ps.setString(i++, state.gamemode());
        ps.setBoolean(i++, state.flightAllowed());
        return i;
    }

    private static int coordinate(PreparedStatement ps, int i, @org.jspecify.annotations.Nullable Double value)
            throws SQLException {
        if (value != null) {
            ps.setDouble(i, value);
        } else {
            ps.setNull(i, Types.DOUBLE);
        }
        return i + 1;
    }
}
