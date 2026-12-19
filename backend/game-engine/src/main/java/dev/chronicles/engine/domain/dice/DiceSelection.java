package dev.chronicles.engine.domain.dice;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** Selection of dice within one term; indices are zero-based. */
public record DiceSelection(Mode mode, int count, List<Integer> indices) {
    public enum Mode { ALL, HIGHEST, LOWEST, EXPLICIT }

    public DiceSelection {
        Objects.requireNonNull(mode, "mode");
        indices = List.copyOf(indices);
        switch (mode) {
            case ALL -> {
                if (count != 0 || !indices.isEmpty()) throw new IllegalArgumentException("ALL has no parameters");
            }
            case HIGHEST, LOWEST -> {
                if (count < 1 || !indices.isEmpty()) throw new IllegalArgumentException("Selection requires a positive count");
            }
            case EXPLICIT -> {
                if (count < 1 || count != indices.size() || new HashSet<>(indices).size() != count
                        || indices.stream().anyMatch(i -> i < 0)) {
                    throw new IllegalArgumentException("Invalid explicit selection");
                }
            }
        }
    }

    public static DiceSelection all() { return new DiceSelection(Mode.ALL, 0, List.of()); }
    public static DiceSelection highest(int count) { return new DiceSelection(Mode.HIGHEST, count, List.of()); }
    public static DiceSelection lowest(int count) { return new DiceSelection(Mode.LOWEST, count, List.of()); }
    public static DiceSelection explicit(List<Integer> indices) {
        return new DiceSelection(Mode.EXPLICIT, indices.size(), indices);
    }

    void validateFor(int diceCount) {
        if (count > diceCount || indices.stream().anyMatch(i -> i >= diceCount)) {
            throw new IllegalArgumentException("Selection exceeds number of dice");
        }
    }
}
