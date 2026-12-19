package dev.chronicles.engine.domain.world;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Logical grid, independent from the generated background image. */
public record TacticalMap(UUID id, UUID campaignId, int width, int height,
                          Map<GridPosition, MapCell> cells) {
    public TacticalMap {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaignId, "campaignId");
        if (width < 1 || height < 1) throw new IllegalArgumentException("Invalid map dimensions");
        cells = Map.copyOf(cells);
        for (GridPosition position : cells.keySet()) {
            if (position.x() >= width || position.y() >= height) {
                throw new IllegalArgumentException("Map cell outside grid bounds");
            }
        }
    }
}
