package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.Objects;

/** Catalog header for a versioned creature definition; stat blocks are a later task. */
public record CreatureDefinition(DefinitionRef ref, String name) {
    public CreatureDefinition {
        Objects.requireNonNull(ref, "ref");
        name = DomainValidation.nonBlank(name, "creature name");
    }
}
