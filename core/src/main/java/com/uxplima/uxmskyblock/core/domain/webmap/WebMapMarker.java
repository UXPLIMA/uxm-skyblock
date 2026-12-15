package com.uxplima.uxmskyblock.core.domain.webmap;

import java.util.Objects;

public record WebMapMarker(
        String markerId,
        String islandId,
        String displayName,
        int minX,
        int minZ,
        int maxX,
        int maxZ,
        String borderColorHex,
        String fillColorHex,
        double fillOpacity,
        int lineWeight,
        String htmlTooltip) {

    public WebMapMarker {
        Objects.requireNonNull(markerId, "markerId must not be null");
        Objects.requireNonNull(islandId, "islandId must not be null");
        Objects.requireNonNull(displayName, "displayName must not be null");
        Objects.requireNonNull(borderColorHex, "borderColorHex must not be null");
        Objects.requireNonNull(fillColorHex, "fillColorHex must not be null");
        Objects.requireNonNull(htmlTooltip, "htmlTooltip must not be null");
    }
}
