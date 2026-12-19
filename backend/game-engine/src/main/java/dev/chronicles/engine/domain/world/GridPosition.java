package dev.chronicles.engine.domain.world;

/** Zero-based integer grid position; x grows right and y grows down. */
public record GridPosition(int x, int y) {
    public GridPosition {
        if (x < 0 || y < 0) throw new IllegalArgumentException("Negative grid coordinate");
    }
}
