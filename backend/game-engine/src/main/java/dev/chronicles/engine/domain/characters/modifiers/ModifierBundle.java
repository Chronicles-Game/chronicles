package dev.chronicles.engine.domain.characters.modifiers;

import java.util.*;

/** All contributions from the same active application, selected or suppressed together.
 * Potency and application order are provided by the owning rules, not inferred from amount.
 */
public record ModifierBundle(ModifierSource source, Optional<String> exclusiveGroup,
                             long potency, long applicationOrder, List<Modifier> modifiers) {
    public ModifierBundle {
        Objects.requireNonNull(source, "source");
        exclusiveGroup = Objects.requireNonNull(exclusiveGroup, "exclusiveGroup").map(ModifierTarget::key);
        if (source.kind() == ModifierSource.Kind.SPELL && exclusiveGroup.isPresent()) {
            throw new IllegalArgumentException("Spell stacking group is derived from spell identity");
        }
        if (applicationOrder < 0) throw new IllegalArgumentException("Negative application order");
        modifiers = List.copyOf(modifiers);
        if (modifiers.isEmpty()) throw new IllegalArgumentException("Empty modifier bundle");
        Set<String> ids = new HashSet<>();
        for (Modifier modifier : modifiers) {
            if (!ids.add(modifier.id())) throw new IllegalArgumentException("Duplicate modifier within source");
        }
    }
    Optional<String> group() {
        if (source.kind() == ModifierSource.Kind.SPELL) {
            return Optional.of("spell:" + source.definition().id());
        }
        return exclusiveGroup.map(group -> "exclusive:" + group);
    }
}
