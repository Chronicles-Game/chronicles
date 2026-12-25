package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.*;

/** Versioned character catalog data, not executable game rules. */
public sealed interface CharacterDefinition permits SkillDefinition,
        CharacterDefinition.ClassDefinition, CharacterDefinition.SubclassDefinition,
        CharacterDefinition.SpeciesDefinition, CharacterDefinition.LineageDefinition, CharacterDefinition.BackgroundDefinition,
        CharacterDefinition.LanguageDefinition, CharacterDefinition.FeatureDefinition,
        CharacterDefinition.MulticlassSlotsDefinition, TrainingDefinition, TrainingProfile, EmptyStartingEquipment, StartingResourcePolicy {
    DefinitionRef ref();
    String name();

    enum Size { TINY, SMALL, MEDIUM, LARGE, HUGE, GARGANTUAN }
    enum FeatureKind {
        CLASS_FEATURE, SUBCLASS_FEATURE, SPECIES_TRAIT, ORIGIN_FEAT, GENERAL_FEAT, FIGHTING_STYLE_FEAT, EPIC_BOON_FEAT;
        public boolean isFeat() {
            return this == ORIGIN_FEAT || this == GENERAL_FEAT || this == FIGHTING_STYLE_FEAT || this == EPIC_BOON_FEAT;
        }
    }
    /** Explicit capabilities required by feats; not inferred from display names. */
    enum FeatureCapability { FIGHTING_STYLE, SPELLCASTING }
    /** Declared feat-selection milestone only; UNSPECIFIED does not mean no other choices. */
    enum FeatureSelection { UNSPECIFIED, ELIGIBLE_FEAT, EPIC_BOON_OR_ELIGIBLE_FEAT, ORIGIN_FEAT_CHOICE, FIGHTING_STYLE_FEAT_CHOICE }

    record ClassDefinition(DefinitionRef ref, String name, int hitDieSides, int maximumClassLevel,
                           int subclassLevel, List<Map<Ability,Integer>> multiclassAbilityAlternatives,
                           Set<Ability> savingThrows, int skillChoiceCount, Set<DefinitionRef> skillOptions,
                           Map<Integer,Set<DefinitionRef>> declaredFeaturesByLevel,
                           Optional<ClassNumericProgression> numericProgression) implements CharacterDefinition {
        public ClassDefinition(DefinitionRef ref,String name,int hitDieSides,int maximumClassLevel,int subclassLevel,
                               List<Map<Ability,Integer>> multiclassAbilityAlternatives,Set<Ability> savingThrows,
                               int skillChoiceCount,Set<DefinitionRef> skillOptions,
                               Map<Integer,Set<DefinitionRef>> declaredFeaturesByLevel) {
            this(ref,name,hitDieSides,maximumClassLevel,subclassLevel,multiclassAbilityAlternatives,
                    savingThrows,skillChoiceCount,skillOptions,declaredFeaturesByLevel,Optional.empty());
        }
        public ClassDefinition {
            Objects.requireNonNull(ref,"ref");
            name = DomainValidation.nonBlank(name,"class name");
            if (hitDieSides < 2 || maximumClassLevel < 1 || subclassLevel < 0 || subclassLevel > maximumClassLevel) {
                throw new IllegalArgumentException("Invalid class progression or hit die");
            }
            multiclassAbilityAlternatives = multiclassAbilityAlternatives.stream().map(Map::copyOf).toList();
            if (multiclassAbilityAlternatives.isEmpty() || multiclassAbilityAlternatives.stream()
                    .flatMap(m -> m.values().stream()).anyMatch(n -> n < 1)) {
                throw new IllegalArgumentException("Invalid multiclass ability requirements");
            }
            savingThrows = Set.copyOf(savingThrows);
            skillOptions = Set.copyOf(skillOptions);
            if (skillChoiceCount < 0 || skillChoiceCount > skillOptions.size()) {
                throw new IllegalArgumentException("Invalid starting class skill count");
            }
            declaredFeaturesByLevel = copyFeatureSchedule(declaredFeaturesByLevel,1,maximumClassLevel);
            Objects.requireNonNull(numericProgression,"numericProgression");
            numericProgression.ifPresent(p -> p.requireCoverage(1,maximumClassLevel));
        }
        /** OR between alternatives, AND between abilities inside one alternative.
         * This is one prerequisite predicate, not a complete level-up authorization. */
        public boolean meetsMulticlassAbilityRequirement(AbilityScores scores) {
            Objects.requireNonNull(scores,"scores");
            return multiclassAbilityAlternatives.stream().anyMatch(alternative -> alternative.entrySet().stream()
                    .allMatch(e -> e.getKey().score(scores) >= e.getValue()));
        }
    }

    record SubclassDefinition(DefinitionRef ref, String name, DefinitionRef parentClass,
                              Map<Integer,Set<DefinitionRef>> declaredFeaturesByLevel,
                              Optional<ClassNumericProgression> numericProgression) implements CharacterDefinition {
        public SubclassDefinition(DefinitionRef ref,String name,DefinitionRef parentClass,
                                  Map<Integer,Set<DefinitionRef>> declaredFeaturesByLevel) {
            this(ref,name,parentClass,declaredFeaturesByLevel,Optional.empty());
        }
        public SubclassDefinition {
            Objects.requireNonNull(ref,"ref");
            name = DomainValidation.nonBlank(name,"subclass name");
            Objects.requireNonNull(parentClass,"parentClass");
            declaredFeaturesByLevel = copyFeatureSchedule(declaredFeaturesByLevel,1,Integer.MAX_VALUE);
            Objects.requireNonNull(numericProgression,"numericProgression");
        }
    }

    /** One optional approved shared slot table per Custom D&D ruleset.
     * Entry zero represents effective caster level 1 (zero is always no slots).
     * No extrapolation beyond its explicit coverage.
     */
    record MulticlassSlotsDefinition(DefinitionRef ref,String name,List<ClassNumericProgression.SpellSlots> levels)
            implements CharacterDefinition {
        public MulticlassSlotsDefinition {
            Objects.requireNonNull(ref,"ref");
            name = DomainValidation.nonBlank(name,"multiclass slot table name");
            levels = List.copyOf(levels);
            if(levels.isEmpty()) throw new IllegalArgumentException("Empty multiclass slot table");
        }
        public ClassNumericProgression.SpellSlots at(int effectiveLevel) {
            if(effectiveLevel<1 || effectiveLevel>levels.size()) {
                throw new IllegalArgumentException("Shared spell slots not defined at that effective level");
            }
            return levels.get(effectiveLevel-1);
        }
    }

    record SpeciesDefinition(DefinitionRef ref, String name, Set<Size> sizes, int baseSpeedFeet,
                             Set<DefinitionRef> traitRefs) implements CharacterDefinition {
        public SpeciesDefinition {
            Objects.requireNonNull(ref,"ref");
            name = DomainValidation.nonBlank(name,"species name");
            sizes = Set.copyOf(sizes);
            if (sizes.isEmpty() || baseSpeedFeet < 0) throw new IllegalArgumentException("Invalid species size or speed");
            traitRefs = Set.copyOf(traitRefs);
        }
    }

    /** A selectable origin variant, linked to exactly one species revision.
     * Optional speed replacement is supported in the creation preview.
     * Declared features are metadata, not executable effects. */
    record LineageDefinition(DefinitionRef ref, String name, DefinitionRef parentSpecies,
                             OptionalInt speedOverrideFeet, Set<DefinitionRef> declaredFeatureRefs,
                             Set<Ability> spellcastingAbilities) implements CharacterDefinition {
        public LineageDefinition(DefinitionRef ref, String name, DefinitionRef parentSpecies,
                                 OptionalInt speedOverrideFeet, Set<DefinitionRef> declaredFeatureRefs) {
            this(ref,name,parentSpecies,speedOverrideFeet,declaredFeatureRefs,Set.of());
        }
        public LineageDefinition {
            Objects.requireNonNull(ref,"ref");
            name = DomainValidation.nonBlank(name,"lineage name");
            Objects.requireNonNull(parentSpecies,"parentSpecies");
            Objects.requireNonNull(speedOverrideFeet,"speedOverrideFeet");
            if (speedOverrideFeet.isPresent() && speedOverrideFeet.getAsInt() < 0) {
                throw new IllegalArgumentException("Invalid lineage speed");
            }
            declaredFeatureRefs = Set.copyOf(declaredFeatureRefs);
            spellcastingAbilities = Set.copyOf(spellcastingAbilities);
        }
    }

    /** Validated, explicit patterns of ability increases (one positive amount per distinct ability).
     * Custom patterns remain data; an empty pattern allows no increase if intentionally configured. */
    record BackgroundDefinition(DefinitionRef ref, String name, Set<Ability> boostAbilities,
                                List<List<Integer>> boostPatterns, int maximumStartingAbility,
                                Set<DefinitionRef> fixedSkills, Set<DefinitionRef> originFeatRefs) implements CharacterDefinition {
        public BackgroundDefinition {
            Objects.requireNonNull(ref,"ref");
            name = DomainValidation.nonBlank(name,"background name");
            boostAbilities = Set.copyOf(boostAbilities);
            boostPatterns = boostPatterns.stream().map(p -> List.copyOf(p).stream().sorted().toList()).toList();
            if (maximumStartingAbility < 1 || boostPatterns.isEmpty()
                    || new HashSet<>(boostPatterns).size() != boostPatterns.size()) {
                throw new IllegalArgumentException("Invalid background ability policy");
            }
            for (List<Integer> pattern : boostPatterns) {
                if (pattern.size() > boostAbilities.size()
                        || pattern.stream().anyMatch(n -> n < 1 || n >= maximumStartingAbility)) {
                    throw new IllegalArgumentException("Invalid background ability pattern");
                }
            }
            fixedSkills = Set.copyOf(fixedSkills);
            originFeatRefs = Set.copyOf(originFeatRefs);
        }

        public AbilityScores applyIncreases(AbilityScores base, Map<Ability,Integer> increases) {
            Objects.requireNonNull(base,"base");
            increases = Map.copyOf(increases);
            if (!boostAbilities.containsAll(increases.keySet()) ||
                    !boostPatterns.contains(increases.values().stream().sorted().toList())) {
                throw new IllegalArgumentException("Ability increases do not match the background policy");
            }
            int[] scores = new int[Ability.values().length];
            for (Ability ability : Ability.values()) {
                int score = Math.addExact(ability.score(base), increases.getOrDefault(ability,0));
                if (score > maximumStartingAbility) throw new IllegalArgumentException("Starting ability cap exceeded");
                scores[ability.ordinal()] = score;
            }
            return new AbilityScores(scores[0],scores[1],scores[2],scores[3],scores[4],scores[5]);
        }
    }

    /** Standard-choice languages are selectable at origin; rare/secret ones need other rule grants. */
    record LanguageDefinition(DefinitionRef ref, String name, boolean standardChoice) implements CharacterDefinition {
        public LanguageDefinition {
            Objects.requireNonNull(ref,"ref");
            name = DomainValidation.nonBlank(name,"language name");
        }
    }

    /** Identity, label and optional explicit acquisition rules. The owning subsystem implements execution. */
    record FeatureDefinition(DefinitionRef ref, String name, FeatureKind kind,
                             FeatureSelection selection,Optional<FeatureGrantRule> grantRule,
                             Optional<FeatRule> featRule,Set<FeatureCapability> capabilities) implements CharacterDefinition {
        /** Compatibility with existing features and unresolved origin metadata. */
        public FeatureDefinition(DefinitionRef ref,String name,FeatureKind kind,FeatureSelection selection,
                                 Optional<FeatureGrantRule> grantRule) {
            this(ref,name,kind,selection,grantRule,Optional.empty(),Set.of());
        }
        public static FeatureDefinition feat(DefinitionRef ref,String name,FeatureKind kind,FeatRule rule) {
            if (!kind.isFeat()) throw new IllegalArgumentException("Expected feat category");
            return new FeatureDefinition(ref,name,kind,FeatureSelection.UNSPECIFIED,Optional.empty(),
                    Optional.of(rule),Set.of());
        }
        public FeatureDefinition(DefinitionRef ref, String name, FeatureKind kind) {
            this(ref,name,kind,FeatureSelection.UNSPECIFIED,Optional.empty());
        }
        public FeatureDefinition(DefinitionRef ref,String name,FeatureKind kind,FeatureSelection selection) {
            this(ref,name,kind,selection,Optional.empty());
        }
        public FeatureDefinition {
            Objects.requireNonNull(ref,"ref");
            name = DomainValidation.nonBlank(name,"feature name");
            Objects.requireNonNull(kind,"kind");
            Objects.requireNonNull(selection,"selection");
            Objects.requireNonNull(grantRule,"grantRule");
            Objects.requireNonNull(featRule,"featRule");
            capabilities = Set.copyOf(capabilities);
            if (featRule.isPresent() && !kind.isFeat()
                    || kind.isFeat() && kind != FeatureKind.ORIGIN_FEAT && featRule.isEmpty())
                throw new IllegalArgumentException("Feat metadata requires a feat category");
            if (!capabilities.isEmpty() && kind != FeatureKind.CLASS_FEATURE && kind != FeatureKind.SUBCLASS_FEATURE)
                throw new IllegalArgumentException("Class feature capabilities require a class/subclass feature");
            boolean classFeature = kind == FeatureKind.CLASS_FEATURE || kind == FeatureKind.SUBCLASS_FEATURE;
            var featGrant = grantRule.flatMap(FeatureGrantRule::featGrant);
            boolean originChoice = kind == FeatureKind.SPECIES_TRAIT && selection == FeatureSelection.ORIGIN_FEAT_CHOICE;
            if (grantRule.isPresent() && !classFeature && !originChoice) {
                throw new IllegalArgumentException("Grant requires a class/subclass feature or a declared origin feat trait");
            }
            if (selection == FeatureSelection.ORIGIN_FEAT_CHOICE && (!originChoice || featGrant.isEmpty()
                    || !featGrant.orElseThrow().allowedKinds().equals(Set.of(FeatureKind.ORIGIN_FEAT)))) {
                throw new IllegalArgumentException("Origin feat trait must grant only origin feats");
            }
            if (selection == FeatureSelection.FIGHTING_STYLE_FEAT_CHOICE && (!classFeature || featGrant.isEmpty()
                    || !featGrant.orElseThrow().allowedKinds().equals(Set.of(FeatureKind.FIGHTING_STYLE_FEAT))
                    || !capabilities.contains(FeatureCapability.FIGHTING_STYLE))) {
                throw new IllegalArgumentException("Fighting style source must declare its capability and category");
            }
            if (grantRule.isPresent() && selection != FeatureSelection.UNSPECIFIED
                    && grantRule.get().featGrant().isEmpty()
                    && (selection != FeatureSelection.ELIGIBLE_FEAT || grantRule.get().abilityIncrease().isEmpty())) {
                throw new IllegalArgumentException("Feat milestone requires a supported feat resolution");
            }
            if (featGrant.isPresent() && (selection==FeatureSelection.UNSPECIFIED
                    || featGrant.orElseThrow().fixedFeat().isPresent() && !originChoice))
                throw new IllegalArgumentException("Feat choice requires a declared selection milestone");
            if (selection != FeatureSelection.UNSPECIFIED && !classFeature && !originChoice) {
                throw new IllegalArgumentException("Feat-selection milestone has an invalid feature kind");
            }
        }
    }

    private static Map<Integer,Set<DefinitionRef>> copyFeatureSchedule(
            Map<Integer,Set<DefinitionRef>> schedule,int minimum,int maximum) {
        Map<Integer,Set<DefinitionRef>> copy = new HashMap<>();
        for (var entry : schedule.entrySet()) {
            int level = entry.getKey();
            if (level < minimum || level > maximum) throw new IllegalArgumentException("Feature outside class levels");
            copy.put(level, Set.copyOf(entry.getValue()));
        }
        return Map.copyOf(copy);
    }
}
