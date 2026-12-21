package dev.chronicles.engine.domain.characters;

/** One applicable rank, not a stack of proficiency bonuses. */
public enum ProficiencyRank {
    NONE, HALF, PROFICIENT, EXPERTISE;

    public int contribution(int bonus) {
        if (bonus < 0) throw new IllegalArgumentException("Negative proficiency bonus");
        return switch (this) {
            case NONE -> 0;
            case HALF -> bonus / 2;
            case PROFICIENT -> bonus;
            case EXPERTISE -> Math.multiplyExact(bonus, 2);
        };
    }
}
