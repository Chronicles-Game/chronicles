package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.Objects;

/** Reference to a versioned option definition and explicit eligibility predicate. */
public record ChoiceOption(DefinitionRef ref, Prerequisite prerequisite) {
    public ChoiceOption {
        Objects.requireNonNull(ref,"ref");
        Objects.requireNonNull(prerequisite,"prerequisite");
    }
}
