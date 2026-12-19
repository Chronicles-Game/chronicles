package dev.chronicles.engine.domain.dice;

import java.util.Objects;

/** One homogeneous dice group, optionally subtracted from the total. */
public record DiceTerm(int count, int sides, int sign, DiceSelection selection, String source) {
    public DiceTerm {
        if (count < 1 || sides < 2) throw new IllegalArgumentException("Invalid dice term");
        if (sign != 1 && sign != -1) throw new IllegalArgumentException("Dice sign must be +1 or -1");
        Objects.requireNonNull(selection, "selection").validateFor(count);
        source = Objects.requireNonNull(source, "source").strip();
        if (source.isEmpty()) throw new IllegalArgumentException("Dice source must not be blank");
    }

    public DiceTerm(int count, int sides) { this(count, sides, 1, DiceSelection.all(), "Dice"); }

    DiceTerm withSelection(DiceSelection newSelection) {
        return new DiceTerm(count, sides, sign, newSelection, source);
    }
}
