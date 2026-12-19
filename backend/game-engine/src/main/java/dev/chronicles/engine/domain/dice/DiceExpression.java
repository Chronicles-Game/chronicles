package dev.chronicles.engine.domain.dice;

import java.util.List;

/** Structured roll request. Text parsing and campaign legality are separate concerns. */
public record DiceExpression(List<DiceTerm> terms, List<RollModifier> modifiers) {
    public DiceExpression {
        terms = List.copyOf(terms);
        modifiers = List.copyOf(modifiers);
        if (terms.isEmpty()) throw new IllegalArgumentException("At least one dice term is required");
    }
}
