package dev.chronicles.engine.domain.common;

import java.util.Objects;
import java.util.UUID;

/** Stable reference to a specific immutable revision of a catalog definition. */
public record DefinitionRef(UUID id, int revision) {
    public DefinitionRef {
        Objects.requireNonNull(id, "id");
        if (revision < 1) throw new IllegalArgumentException("Definition revision must be positive");
    }
}
