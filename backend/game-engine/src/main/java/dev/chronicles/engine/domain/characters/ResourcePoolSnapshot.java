package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.Objects;

/** Versioned resource pool state, distinct from the resource's rule definition. */
public record ResourcePoolSnapshot(DefinitionRef ref, int capacity, int available) {
    public ResourcePoolSnapshot {
        Objects.requireNonNull(ref,"ref");
        if (capacity < 0 || available < 0 || available > capacity) {
            throw new IllegalArgumentException("Invalid resource pool state");
        }
    }
}
