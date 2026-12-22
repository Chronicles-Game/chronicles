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
        return resolveAbilityScore(scores,ability,context,bundles).value();
    }

    private static ModifierResolution resolveAbilityScore(AbilityScores scores,Ability ability,ModifierContext context,
                                                           Collection<ModifierBundle> bundles) {
        var resolution = ModifierResolver.resolve(context, ability.score(scores),
                Set.of(ModifierTarget.ability(ability)), bundles);
        if (resolution.value() < 1) throw new IllegalArgumentException("Effective ability score requires owning rule resolution");
        return resolution;
    }

    /** Calculate a D20 test bonus/mode without drawing any dice. The owning
     * service selects the correct ability, proficiency rank and specific targets.
     */
    public static ModifierResolution resolveD20(AbilityScores scores, Ability ability, int proficiencyBonus,
                                                ProficiencyRank rank, ModifierContext context,
                                                Set<ModifierTarget> specificTargets,
                                                Collection<ModifierBundle> bundles) {
        return resolveD20Detailed(scores,ability,proficiencyBonus,rank,context,specificTargets,bundles).roll();
    }

    /** Full immutable calculation evidence, including ability-score changes before
     * their conversion to a modifier and the applied proficiency contribution.
     */
    public record D20Calculation(Ability ability,ModifierResolution abilityScore,int proficiencyBonus,
                                 ProficiencyRank rank,ModifierResolution roll) {
        public D20Calculation {
            Objects.requireNonNull(ability); Objects.requireNonNull(abilityScore);
            Objects.requireNonNull(rank); Objects.requireNonNull(roll);
            if (abilityScore.kind()!=ModifierTarget.Kind.VALUE || abilityScore.value()<1 ||
                    roll.kind()!=ModifierTarget.Kind.D20 ||
                    roll.base()!=Math.addExact(Math.floorDiv(abilityScore.value()-10,2),rank.contribution(proficiencyBonus)))
                throw new IllegalArgumentException("Inconsistent D20 calculation");
        }
        public int abilityModifier() { return Math.floorDiv(abilityScore.value()-10,2); }
        public int proficiencyContribution() { return rank.contribution(proficiencyBonus); }
    }

    public static D20Calculation resolveD20Detailed(AbilityScores scores,Ability ability,int proficiencyBonus,
                                                     ProficiencyRank rank,ModifierContext context,
                                                     Set<ModifierTarget> specificTargets,
                                                     Collection<ModifierBundle> bundles) {
        List<ModifierBundle> active = List.copyOf(bundles);
        var effective = resolveAbilityScore(scores,ability,context,active);
        int base = Math.addExact(Math.floorDiv(effective.value()-10,2),rank.contribution(proficiencyBonus));
        Set<ModifierTarget> targets = new HashSet<>(specificTargets);
        targets.add(ModifierTarget.D20_TEST);
        var roll=ModifierResolver.resolve(context,base,targets,active);
        return new D20Calculation(ability,effective,proficiencyBonus,rank,roll);
    }

    public static int passivePerception(AbilityScores scores, int bonus, ProficiencyRank rank) {
        return Math.addExact(10, testModifier(scores, Ability.WISDOM, bonus, rank));
    }
}
