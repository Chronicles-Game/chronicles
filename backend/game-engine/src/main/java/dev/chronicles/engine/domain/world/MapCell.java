package dev.chronicles.engine.domain.world;

/** Initial static terrain data. Traversability alone does not authorize movement. */
public record MapCell(boolean traversable) {}
