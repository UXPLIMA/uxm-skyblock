package com.uxplima.uxmskyblock.bukkit.boundary;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.uxmskyblock.core.application.border.IslandBorderService;
import com.uxplima.uxmskyblock.core.application.boundary.IslandBoundaryService;
import com.uxplima.uxmskyblock.core.domain.identity.PlayerUuid;
import com.uxplima.uxmskyblock.core.domain.island.IslandBounds;
import com.uxplima.uxmskyblock.core.domain.island.IslandMember;

public final class IslandEdgeRedraw {

    @FunctionalInterface
    public interface WhereTheyStand {
        Optional<StandingAt> of(PlayerUuid playerUuid);
    }

    public record StandingAt(String worldName, int blockX, int blockZ) {
        public StandingAt {
            Objects.requireNonNull(worldName, "worldName must not be null");
        }
    }

    private final IslandBoundaryService boundary;
    private final WhereTheyStand players;

    public IslandEdgeRedraw(IslandBoundaryService boundary, WhereTheyStand players) {
        this.boundary = Objects.requireNonNull(boundary, "boundary must not be null");
        this.players = Objects.requireNonNull(players, "players must not be null");
    }

    public int show(IslandBorderService.Moved moved) {
        Objects.requireNonNull(moved, "moved must not be null");
        IslandBounds after = moved.location().bounds();
        IslandBounds before = IslandBounds.fromCenterAndRadius(after.centerX(), after.centerZ(), moved.fromRadius());

        int shown = 0;
        for (IslandMember member : moved.island().members().values()) {
            Optional<StandingAt> standing = players.of(member.playerUuid());
            if (standing.isEmpty()) {
                continue;
            }
            StandingAt at = standing.get();
            if (!at.worldName().equals(moved.location().worldName()) || !after.contains(at.blockX(), at.blockZ())) {
                continue;
            }
            boundary.handleIslandExpand(member.playerUuid(), before, after, 0L);
            shown++;
        }
        return shown;
    }
}
