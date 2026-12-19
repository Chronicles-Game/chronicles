package dev.chronicles.engine.domain.dice;

import java.util.Objects;

/**
 * View of a standard D20 roll. The primary group is term zero. Its chosen
 * effective face is independent of additional dice and fixed modifiers.
 * Attack/critical/save semantics belong to the rule system, not this record.
 */
public record D20RollResult(RollMode mode, RollResult roll) {
    public D20RollResult {
        var expected = Objects.requireNonNull(mode, "mode").primaryTerm();
        var actual = Objects.requireNonNull(roll, "roll").expression().terms().getFirst();
        if (actual.count() != expected.count() || actual.sides() != 20 || actual.sign() != 1
                || !actual.selection().equals(expected.selection())) {
            throw new IllegalArgumentException("Invalid primary D20 term for mode");
        }
    }

    public DieResult selectedDie() {
        return roll.selectedDice().stream().filter(die -> die.ref().termIndex() == 0)
                .findFirst().orElseThrow();
    }

    public int effectiveD20Face() { return selectedDie().effectiveFace(); }
    public long total() { return roll.total(); }
}
