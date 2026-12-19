package dev.chronicles.engine.domain.magic;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.Objects;

/** Catalog header for a spell; spell rules and targeting are implemented separately. */
public record SpellDefinition(DefinitionRef ref, String name) {
    public SpellDefinition {
        Objects.requireNonNull(ref, "ref");
        name = DomainValidation.nonBlank(name, "spell name");
    }
}
