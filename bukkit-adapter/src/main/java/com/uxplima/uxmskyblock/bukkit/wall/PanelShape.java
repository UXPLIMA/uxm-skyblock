package com.uxplima.uxmskyblock.bukkit.wall;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.uxplima.uxmskyblock.core.domain.wall.WallSegment;

public final class PanelShape {

    static final double INSIDE = 0.01;

    static final float THICKNESS = 0.02f;

    static final float TEXT_WIDTH = 0.125f;

    static final float TEXT_HEIGHT = 0.25f;

    static final float TEXT_DROP = 0.0f;

    public record Panel(
            double x,
            double y,
            double z,
            float yaw,
            float moveX,
            float moveY,
            float moveZ,
            float scaleX,
            float scaleY,
            float scaleZ,
            float width,
            float height) {}

    private PanelShape() {}

    public static List<Panel> of(WallSegment wall, WallStyle.Kind kind, int bottom, int top, int slice) {
        Objects.requireNonNull(wall, "wall must not be null");
        Objects.requireNonNull(kind, "kind must not be null");
        List<Panel> panels = new ArrayList<>();
        for (int y = bottom; y < top; y += slice) {
            float height = Math.min(slice, top - y);
            switch (kind) {
                case COLOUR -> {
                    panels.add(colour(wall, y, height, false));
                    panels.add(colour(wall, y, height, true));
                }
                case BLOCK -> panels.add(block(wall, y, height));
            }
        }
        return List.copyOf(panels);
    }

    private static double[] standing(WallSegment wall) {
        double middle = (wall.from() + wall.to()) / 2.0;
        return switch (wall.side()) {
            case NORTH -> new double[] {middle, wall.line() + INSIDE};
            case SOUTH -> new double[] {middle, wall.line() - INSIDE};
            case WEST -> new double[] {wall.line() + INSIDE, middle};
            case EAST -> new double[] {wall.line() - INSIDE, middle};
        };
    }

    private static Panel colour(WallSegment wall, int y, float height, boolean back) {
        double[] at = standing(wall);
        float yaw = wall.side().alongX() ? (back ? 180f : 0f) : (back ? -90f : 90f);
        float length = wall.length();
        return new Panel(
                at[0],
                y,
                at[1],
                yaw,
                0f,
                -TEXT_DROP,
                0f,
                length / TEXT_WIDTH,
                height / TEXT_HEIGHT,
                1f,
                length + 1f,
                height);
    }

    private static Panel block(WallSegment wall, int y, float height) {
        double[] at = standing(wall);
        float length = wall.length();
        float half = THICKNESS / 2f;
        if (wall.side().alongX()) {
            return new Panel(
                    at[0],
                    y,
                    at[1],
                    0f,
                    (float) (wall.from() - at[0]),
                    0f,
                    (float) (wall.line() - at[1]) - half,
                    length,
                    height,
                    THICKNESS,
                    length + 1f,
                    height);
        }
        return new Panel(
                at[0],
                y,
                at[1],
                0f,
                (float) (wall.line() - at[0]) - half,
                0f,
                (float) (wall.from() - at[1]),
                THICKNESS,
                height,
                length,
                length + 1f,
                height);
    }
}
