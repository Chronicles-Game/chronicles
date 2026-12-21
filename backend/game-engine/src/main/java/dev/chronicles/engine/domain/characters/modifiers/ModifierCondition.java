package dev.chronicles.engine.domain.characters.modifiers;

import java.util.*;

/** All required facts must hold and no forbidden fact may hold. No executable scripts. */
public record ModifierCondition(Set<String> required, Set<String> forbidden) {
    public static final ModifierCondition ALWAYS = new ModifierCondition(Set.of(), Set.of());
    public ModifierCondition {
        required = facts(required);
        forbidden = facts(forbidden);
        if (!Collections.disjoint(required, forbidden)) {
            throw new IllegalArgumentException("Contradictory modifier conditions");
        }
    }
    static Set<String> facts(Set<String> input) {
        Set<String> result = new HashSet<>();
        for (String fact : input) {
            if (!result.add(ModifierTarget.key(fact))) throw new IllegalArgumentException("Duplicate modifier fact");
        }
        return Set.copyOf(result);
    }
    public boolean matches(Set<String> facts) {
        return facts.containsAll(required) && Collections.disjoint(facts, forbidden);
    }
}
