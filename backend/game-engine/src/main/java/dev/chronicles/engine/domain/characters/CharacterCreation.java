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
        ClassDefinition c = catalog.require(draft.characterClass(),ClassDefinition.class);
        SpeciesDefinition s = catalog.require(draft.species(),SpeciesDefinition.class);
        BackgroundDefinition b = catalog.require(draft.background(),BackgroundDefinition.class);

        if (!s.sizes().contains(draft.size())) throw new IllegalArgumentException("Size not allowed for species");
        Optional<LineageDefinition> lineage = catalog.validateLineage(s.ref(),draft.lineage());
        Set<Ability> lineageAbilities = lineage.map(LineageDefinition::spellcastingAbilities).orElse(Set.of());
        if (lineageAbilities.isEmpty() ? draft.lineageSpellcastingAbility().isPresent()
                : draft.lineageSpellcastingAbility().isEmpty() || !lineageAbilities.contains(draft.lineageSpellcastingAbility().get())) {
            throw new IllegalArgumentException("Missing or unavailable lineage spellcasting ability");
        }
        int startingSpeed = lineage.map(l -> l.speedOverrideFeet().orElse(s.baseSpeedFeet())).orElse(s.baseSpeedFeet());
        Set<DefinitionRef> features = new HashSet<>(s.traitRefs());
        lineage.ifPresent(l -> features.addAll(l.declaredFeatureRefs()));
        features.addAll(c.declaredFeaturesByLevel().getOrDefault(1,Set.of()));
        features.addAll(b.originFeatRefs());
        if (draft.subclass().isPresent()) {
            DefinitionRef selected = draft.subclass().get();
            catalog.validateSubclass(c.ref(),1,selected);
            features.addAll(catalog.require(selected,SubclassDefinition.class).declaredFeaturesByLevel().getOrDefault(1,Set.of()));
        } else if (c.subclassLevel() == 1) {
            throw new IllegalArgumentException("Subclass selection required at level one");
        }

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
        if (draft.classSkills().size() != c.skillChoiceCount()) {
            throw new IllegalArgumentException("Incorrect number of class skill choices");
        }
        for (DefinitionRef skill : draft.classSkills()) {
            catalog.require(skill,SkillDefinition.class);
            if (!c.skillOptions().contains(skill) || ranks.putIfAbsent(skill,ProficiencyRank.PROFICIENT) != null) {
                throw new IllegalArgumentException("Unavailable or duplicate class skill choice");
            }
        }

        Set<DefinitionRef> languages = new HashSet<>();
        languages.add(catalog.commonLanguage());
        if (draft.additionalLanguages().size() != 2) {
            throw new IllegalArgumentException("Select two different additional origin languages");
        }
        for (DefinitionRef ref : draft.additionalLanguages()) {
            LanguageDefinition language = catalog.require(ref,LanguageDefinition.class);
            if (!language.standardChoice() || !languages.add(ref)) {
                throw new IllegalArgumentException("Unavailable or duplicate origin language");
            }
        }
        int hp = Math.max(1,Math.addExact(c.hitDieSides(),CharacterStatistics.abilityModifier(abilities,Ability.CONSTITUTION)));
        return new Preview(draft,abilities,hp,progressionRules.proficiencyBonus(1),startingSpeed,c.savingThrows(),
                new SkillProficiencies(ranks),languages,features);
    }
}
