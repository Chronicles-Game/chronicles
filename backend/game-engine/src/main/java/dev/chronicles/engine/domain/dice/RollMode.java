package dev.chronicles.engine.domain.dice;

/** Standard D&D 2024 mode; custom selections use DiceSelection independently. */
public enum RollMode {
    NORMAL, ADVANTAGE, DISADVANTAGE;

    public static RollMode fromSources(boolean hasAdvantage, boolean hasDisadvantage) {
        if (hasAdvantage == hasDisadvantage) return NORMAL;
        return hasAdvantage ? ADVANTAGE : DISADVANTAGE;
    }

    DiceTerm primaryTerm() {
        return switch (this) {
            case NORMAL -> new DiceTerm(1, 20, 1, DiceSelection.all(), "D20");
            case ADVANTAGE -> new DiceTerm(2, 20, 1, DiceSelection.highest(1), "D20");
            case DISADVANTAGE -> new DiceTerm(2, 20, 1, DiceSelection.lowest(1), "D20");
        };
    }
}
