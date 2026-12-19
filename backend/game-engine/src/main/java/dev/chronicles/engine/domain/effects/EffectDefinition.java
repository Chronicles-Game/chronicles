package dev.chronicles.engine.domain.effects;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.Objects;

/** Versioned definition header for an effect. Its mechanics and duration are deferred. */
public record EffectDefinition(DefinitionRef ref, String name) {
    public EffectDefinition {
        Objects.requireNonNull(ref, "ref");
        name = DomainValidation.nonBlank(name, "effect name");
    }
}
