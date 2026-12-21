package dev.chronicles.engine.domain.characters;

import java.util.*;
import dev.chronicles.engine.domain.characters.modifiers.*;

/** Base calculations and context-aware projections from already-resolved modifiers. */
public final class CharacterStatistics {
    private CharacterStatistics() {}

    public static int abilityModifier(AbilityScores scores, Ability ability) {
        return Math.floorDiv(Objects.requireNonNull(ability).score(Objects.requireNonNull(scores)) - 10, 2);
    }

    public static int testModifier(AbilityScores scores, Ability ability, int bonus, ProficiencyRank rank) {
        return Math.addExact(abilityModifier(scores, ability), Objects.requireNonNull(rank).contribution(bonus));
    }

    /** Effective score is a projection only, not a permanent change to AbilityScores. */
    public static int effectiveAbilityScore(AbilityScores scores, Ability ability, ModifierContext context,
                                             Collection<ModifierBundle> bundles) {
        int value = ModifierResolver.resolve(context, ability.score(scores),
                Set.of(ModifierTarget.ability(ability)), bundles).value();
        if (value < 1) throw new IllegalArgumentException("Effective ability score requires owning rule resolution");
        return value;
    }

    /** Calculate a D20 test bonus/mode without drawing any dice. The owning
     * service selects the correct ability, proficiency rank and specific targets.
     */
    public static ModifierResolution resolveD20(AbilityScores scores, Ability ability, int proficiencyBonus,
                                                ProficiencyRank rank, ModifierContext context,
                                                Set<ModifierTarget> specificTargets,
                                                Collection<ModifierBundle> bundles) {
        List<ModifierBundle> active = List.copyOf(bundles);
        int effective = effectiveAbilityScore(scores, ability, context, active);
        int base = Math.addExact(Math.floorDiv(effective - 10, 2), rank.contribution(proficiencyBonus));
        Set<ModifierTarget> targets = new HashSet<>(specificTargets);
        targets.add(ModifierTarget.D20_TEST);
        return ModifierResolver.resolve(context, base, targets, active);
    }

    public static int passivePerception(AbilityScores scores, int bonus, ProficiencyRank rank) {
        return Math.addExact(10, testModifier(scores, Ability.WISDOM, bonus, rank));
    }
}
