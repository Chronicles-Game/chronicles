package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** A versioned group of options. Does not make selections on a player's behalf. */
public record ChoiceGroup(DefinitionRef ref, int minimumChoices, int maximumChoices, List<ChoiceOption> options) {
    public ChoiceGroup {
        Objects.requireNonNull(ref,"ref");
        options = List.copyOf(options);
        if (minimumChoices < 0 || maximumChoices < minimumChoices || maximumChoices > options.size()) {
            throw new IllegalArgumentException("Invalid choice count");
        }
        Set<UUID> ids = new HashSet<>();
        for (ChoiceOption option : options) {
            if (!ids.add(option.ref().id())) throw new IllegalArgumentException("Duplicate option identity");
        }
    }

    public List<DefinitionRef> eligibleOptions(ChoiceContext context) {
        Objects.requireNonNull(context,"context");
        return options.stream().filter(option -> option.prerequisite().satisfiedBy(context))
                .map(ChoiceOption::ref).toList();
    }

    public void validateSelection(ChoiceContext context, List<DefinitionRef> selection) {
        selection = List.copyOf(selection);
        if (selection.size() < minimumChoices || selection.size() > maximumChoices
                || new HashSet<>(selection).size() != selection.size()
                || !eligibleOptions(context).containsAll(selection)) {
            throw new IllegalArgumentException("Invalid or unavailable character selection");
        }
    }
}
