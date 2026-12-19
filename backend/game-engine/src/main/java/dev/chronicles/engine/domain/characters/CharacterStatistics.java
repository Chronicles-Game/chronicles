package dev.chronicles.engine.domain.characters;

import java.util.Objects;

/** Base calculations. Context-dependent modifiers/effects belong to their rule services. */
public final class CharacterStatistics {
    private CharacterStatistics() {}

    public static int abilityModifier(AbilityScores scores, Ability ability) {
        return Math.floorDiv(Objects.requireNonNull(ability).score(Objects.requireNonNull(scores)) - 10, 2);
    }

    public static int testModifier(AbilityScores scores, Ability ability, int bonus, ProficiencyRank rank) {
        return Math.addExact(abilityModifier(scores, ability), Objects.requireNonNull(rank).contribution(bonus));
    }

    public static int passivePerception(AbilityScores scores, int bonus, ProficiencyRank rank) {
        return Math.addExact(10, testModifier(scores, Ability.WISDOM, bonus, rank));
    }
}
