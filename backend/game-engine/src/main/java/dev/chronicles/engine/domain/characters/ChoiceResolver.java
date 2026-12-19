package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Validates one set of independent choice groups against an established context.
 * Dependent choices must be resolved in an explicit ordered rule operation. */
public final class ChoiceResolver {
    private ChoiceResolver() {}

    public static void validate(List<ChoiceGroup> groups, ChoiceContext context,
                                Map<DefinitionRef,List<DefinitionRef>> selections) {
        groups = List.copyOf(groups);
        selections = Map.copyOf(selections);
        Set<UUID> logicalIds = new HashSet<>();
        Set<DefinitionRef> known = new HashSet<>();
        for (ChoiceGroup group : groups) {
            if (!logicalIds.add(group.ref().id())) throw new IllegalArgumentException("Duplicate choice group identity");
            known.add(group.ref());
            group.validateSelection(context,selections.getOrDefault(group.ref(),List.of()));
        }
        if (!known.containsAll(selections.keySet())) throw new IllegalArgumentException("Unknown choice group");
    }
}
