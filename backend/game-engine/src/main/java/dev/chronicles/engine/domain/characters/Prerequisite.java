package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.Map;
import java.util.Set;

/** Supported AND predicates; additional predicate types need explicit engine support. */
public record Prerequisite(int minimumLevel, Map<Ability,Integer> minimumScores, Set<DefinitionRef> requiredFeatures) {
    public Prerequisite {
        if (minimumLevel < 1) throw new IllegalArgumentException("Invalid prerequisite level");
        minimumScores = Map.copyOf(minimumScores);
        requiredFeatures = Set.copyOf(requiredFeatures);
        if (minimumScores.values().stream().anyMatch(value -> value < 1)) {
            throw new IllegalArgumentException("Invalid required ability score");
        }
    }

    public static Prerequisite none() { return new Prerequisite(1,Map.of(),Set.of()); }

    public boolean satisfiedBy(ChoiceContext context) {
        return context.level() >= minimumLevel
                && minimumScores.entrySet().stream().allMatch(e -> e.getKey().score(context.abilities()) >= e.getValue())
                && context.acquiredFeatures().containsAll(requiredFeatures);
    }
}
