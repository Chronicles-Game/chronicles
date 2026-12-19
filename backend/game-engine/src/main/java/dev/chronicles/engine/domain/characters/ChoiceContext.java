package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.Objects;
import java.util.Set;

/** Trusted, already established state used to determine currently eligible options. */
public record ChoiceContext(int level, AbilityScores abilities, Set<DefinitionRef> acquiredFeatures) {
    public ChoiceContext {
        if (level < 1) throw new IllegalArgumentException("Invalid choice context level");
        Objects.requireNonNull(abilities,"abilities");
        acquiredFeatures = Set.copyOf(acquiredFeatures);
    }
}
