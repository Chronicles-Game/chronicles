package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.dice.RollResult;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import java.util.*;

/**
 * Level-one selection preview shared by Strict and Custom D&D. It validates
 * supported creation inputs and calculates base values, not a playable character.
 * No runtime character is created and no feature or equipment is executed here.
 */
public final class CharacterCreation {
    private CharacterCreation() {}

    public enum AbilityMethod { STANDARD_ARRAY, POINT_BUY, ROLLED }

    /** Player choices only; definitions are never taken directly from the player. */
    public record Draft(DefinitionRef characterClass,Optional<DefinitionRef> subclass,
                        DefinitionRef species,Size size,DefinitionRef background,
                        AbilityMethod abilityMethod,AbilityScores baseAbilities,
                        Map<Ability,Integer> abilityIncreases,List<DefinitionRef> classSkills,
                        List<DefinitionRef> additionalLanguages, Optional<DefinitionRef> lineage,
                        Optional<Ability> lineageSpellcastingAbility) {
        public Draft(DefinitionRef characterClass,Optional<DefinitionRef> subclass,
                     DefinitionRef species,Size size,DefinitionRef background,
                     AbilityMethod abilityMethod,AbilityScores baseAbilities,
                     Map<Ability,Integer> abilityIncreases,List<DefinitionRef> classSkills,
                     List<DefinitionRef> additionalLanguages) {
            this(characterClass,subclass,species,size,background,abilityMethod,baseAbilities,
                    abilityIncreases,classSkills,additionalLanguages,Optional.empty(),Optional.empty());
        }

        public Draft(DefinitionRef characterClass,Optional<DefinitionRef> subclass,
                     DefinitionRef species,Size size,DefinitionRef background,
                     AbilityMethod abilityMethod,AbilityScores baseAbilities,
                     Map<Ability,Integer> abilityIncreases,List<DefinitionRef> classSkills,
                     List<DefinitionRef> additionalLanguages,Optional<DefinitionRef> lineage) {
            this(characterClass,subclass,species,size,background,abilityMethod,baseAbilities,
                    abilityIncreases,classSkills,additionalLanguages,lineage,Optional.empty());
        }

        public Draft {
            Objects.requireNonNull(characterClass,"characterClass");
            Objects.requireNonNull(subclass,"subclass");
            Objects.requireNonNull(species,"species");
            Objects.requireNonNull(lineage,"lineage");
            Objects.requireNonNull(lineageSpellcastingAbility,"lineageSpellcastingAbility");
            Objects.requireNonNull(size,"size");
            Objects.requireNonNull(background,"background");
            Objects.requireNonNull(abilityMethod,"abilityMethod");
            Objects.requireNonNull(baseAbilities,"baseAbilities");
            abilityIncreases = Map.copyOf(abilityIncreases);
            classSkills = List.copyOf(classSkills);
            additionalLanguages = List.copyOf(additionalLanguages);
        }
    }

    /** Base HP/speed/skills are BEFORE feature-specific changes and choices.
     * The preview must never be persisted as a finalized playable character. */
    public record Preview(Draft draft,AbilityScores abilities,int baseStartingHp,int proficiencyBonus,
                          int baseSpeedFeet,Set<Ability> savingThrowProficiencies,SkillProficiencies skills,
                          Set<DefinitionRef> languages,Set<DefinitionRef> declaredFeatureRefs) {
        public Preview {
            savingThrowProficiencies = Set.copyOf(savingThrowProficiencies);
            languages = Set.copyOf(languages);
            declaredFeatureRefs = Set.copyOf(declaredFeatureRefs);
        }
    }

    /** Rolls and custom progression are trusted, server-resolved session data. */
    public static Preview preview(Campaign campaign,CharacterCatalog catalog,Draft draft,
                                  List<RollResult> trustedRolls,Optional<CustomProgression> progression) {
        Objects.requireNonNull(catalog,"catalog").validateScope(campaign);
        Objects.requireNonNull(draft,"draft");
        trustedRolls = List.copyOf(trustedRolls);
        ProgressionRules progressionRules = ProgressionRules.resolve(campaign.settings(),progression);
        CharacterOrigin origin = CharacterOrigin.fromDraft(catalog, draft);
        ClassDefinition c = catalog.require(draft.characterClass(),ClassDefinition.class);
        BackgroundDefinition b = catalog.require(draft.background(),BackgroundDefinition.class);
        int startingSpeed = origin.baseSpeedFeet(catalog);
        Set<DefinitionRef> features = new HashSet<>(origin.originFeatureRefs(catalog));
        features.addAll(c.declaredFeaturesByLevel().getOrDefault(1,Set.of()));
        draft.subclass().ifPresent(ref -> features.addAll(catalog.require(ref,SubclassDefinition.class)
                .declaredFeaturesByLevel().getOrDefault(1,Set.of())));

        if (draft.abilityMethod() != AbilityMethod.ROLLED && !trustedRolls.isEmpty()) {
            throw new IllegalArgumentException("Unexpected ability generation rolls");
        }
        switch (draft.abilityMethod()) {
            case STANDARD_ARRAY -> AbilityGeneration.validateStandardArray(draft.baseAbilities());
            case POINT_BUY -> AbilityGeneration.pointBuyCost(draft.baseAbilities());
            case ROLLED -> AbilityGeneration.validateRolledAssignment(draft.baseAbilities(),trustedRolls);
        }
        AbilityScores abilities = b.applyIncreases(draft.baseAbilities(),draft.abilityIncreases());

        Map<DefinitionRef,ProficiencyRank> ranks = new HashMap<>();
        b.fixedSkills().forEach(ref -> ranks.put(ref,ProficiencyRank.PROFICIENT));
        draft.classSkills().forEach(ref -> ranks.put(ref,ProficiencyRank.PROFICIENT));
        Set<DefinitionRef> languages = origin.languages(catalog);
        int hp = Math.max(1,Math.addExact(c.hitDieSides(),CharacterStatistics.abilityModifier(abilities,Ability.CONSTITUTION)));
        return new Preview(draft,abilities,hp,progressionRules.proficiencyBonus(1),startingSpeed,c.savingThrows(),
                new SkillProficiencies(ranks),languages,features);
    }
}
