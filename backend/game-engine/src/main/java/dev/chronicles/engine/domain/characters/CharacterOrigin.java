package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.TrainingProfile.Phase;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.Milestone;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Immutable level-one identity and selected origin, not another copy of live abilities or HP.
 * All references identify exact approved definition revisions.
 */
public record CharacterOrigin(DefinitionRef startingClass, Optional<DefinitionRef> startingSubclass,
                              DefinitionRef species, Size size, DefinitionRef background,
                              Optional<DefinitionRef> lineage, Optional<Ability> lineageSpellcastingAbility,
                              List<DefinitionRef> initialClassSkills, List<DefinitionRef> additionalLanguages) {
    public CharacterOrigin {
        Objects.requireNonNull(startingClass, "startingClass");
        Objects.requireNonNull(startingSubclass, "startingSubclass");
        Objects.requireNonNull(species, "species");
        Objects.requireNonNull(size, "size");
        Objects.requireNonNull(background, "background");
        Objects.requireNonNull(lineage, "lineage");
        Objects.requireNonNull(lineageSpellcastingAbility, "lineageSpellcastingAbility");
        initialClassSkills = List.copyOf(initialClassSkills);
        additionalLanguages = List.copyOf(additionalLanguages);
        if (new HashSet<>(initialClassSkills).size() != initialClassSkills.size()
                || additionalLanguages.size() != 2 || new HashSet<>(additionalLanguages).size() != 2) {
            throw new IllegalArgumentException("Duplicate initial skills or invalid origin language count");
        }
    }

    public static CharacterOrigin fromDraft(CharacterCatalog catalog, CharacterCreation.Draft draft) {
        var origin = new CharacterOrigin(draft.characterClass(), draft.subclass(), draft.species(), draft.size(),
                draft.background(), draft.lineage(), draft.lineageSpellcastingAbility(), draft.classSkills(),
                draft.additionalLanguages());
        origin.validateSelection(catalog);
        return origin;
    }

    /** Shared selection validation, including for trusted saved origin data.
     * The creation service separately validates rolled/point-buy/array scores.
     */
    public void validateSelection(CharacterCatalog catalog) {
        ClassDefinition cls = catalog.require(startingClass, ClassDefinition.class);
        SpeciesDefinition selectedSpecies = catalog.require(species, SpeciesDefinition.class);
        BackgroundDefinition bg = catalog.require(background, BackgroundDefinition.class);
        ClassLevels.start(catalog, startingClass, startingSubclass);
        if (!selectedSpecies.sizes().contains(size)) throw new IllegalArgumentException("Size not allowed for species");
        var variant = catalog.validateLineage(species, lineage);
        Set<Ability> abilities = variant.map(LineageDefinition::spellcastingAbilities).orElse(Set.of());
        if (abilities.isEmpty() ? lineageSpellcastingAbility.isPresent()
                : lineageSpellcastingAbility.isEmpty() || !abilities.contains(lineageSpellcastingAbility.get())) {
            throw new IllegalArgumentException("Missing or unavailable lineage spellcasting ability");
        }
        if (initialClassSkills.size() != cls.skillChoiceCount()) {
            throw new IllegalArgumentException("Incorrect number of class skill choices");
        }
        for (var skill : initialClassSkills) {
            catalog.require(skill, SkillDefinition.class);
            if (!cls.skillOptions().contains(skill) || bg.fixedSkills().contains(skill)) {
                throw new IllegalArgumentException("Unavailable or duplicate class skill choice");
            }
        }
        for (var language : additionalLanguages) {
            if (!catalog.require(language, LanguageDefinition.class).standardChoice()
                    || language.equals(catalog.commonLanguage())) {
                throw new IllegalArgumentException("Unavailable or duplicate origin language");
            }
        }
    }

    public int baseSpeedFeet(CharacterCatalog catalog) {
        var selectedSpecies = catalog.require(species, SpeciesDefinition.class);
        return catalog.validateLineage(species, lineage)
                .map(l -> l.speedOverrideFeet().orElse(selectedSpecies.baseSpeedFeet()))
                .orElse(selectedSpecies.baseSpeedFeet());
    }

    public Set<DefinitionRef> languages(CharacterCatalog catalog) {
        Set<DefinitionRef> refs = new HashSet<>(additionalLanguages);
        refs.add(catalog.commonLanguage());
        return Set.copyOf(refs);
    }

    /** Declared origin capabilities; no implied acquisition or execution. */
    public Set<DefinitionRef> originFeatureRefs(CharacterCatalog catalog) {
        Set<DefinitionRef> result = new HashSet<>(catalog.require(species, SpeciesDefinition.class).traitRefs());
        result.addAll(catalog.require(background, BackgroundDefinition.class).originFeatRefs());
        catalog.validateLineage(species, lineage).ifPresent(l -> result.addAll(l.declaredFeatureRefs()));
        return Set.copyOf(result);
    }

    /** Exact feat-grant occurrences from the selected origin, without executing any trait effects. */
    Map<Milestone,FeatureGrantRule> originFeatGrants(CharacterCatalog catalog) {
        Map<Milestone,FeatureGrantRule> grants = new HashMap<>();
        var bg = catalog.require(background,BackgroundDefinition.class);
        bg.originFeatRefs().forEach(ref -> grants.put(new Milestone(background,1,ref),FeatureGrantRule.fixedOriginFeat(ref)));
        addTraitGrants(catalog,species,catalog.require(species,SpeciesDefinition.class).traitRefs(),grants);
        catalog.validateLineage(species,lineage).ifPresent(l -> addTraitGrants(catalog,l.ref(),l.declaredFeatureRefs(),grants));
        return Map.copyOf(grants);
    }

    private static void addTraitGrants(CharacterCatalog catalog,DefinitionRef owner,Set<DefinitionRef> traits,
                                       Map<Milestone,FeatureGrantRule> grants) {
        for (var ref : traits) {
            var trait = catalog.require(ref,FeatureDefinition.class);
            trait.grantRule().filter(r -> r.featGrant().isPresent())
                    .ifPresent(rule -> grants.put(new Milestone(owner,1,ref),rule));
        }
    }

    /** Cross-check saved provenance against this character's actual initial selections.
     * Trusted saved data is not a fresh creation command or a replay of the original dice.
     */
    void validateRuntime(CharacterCatalog catalog, ClassLevels levels, ProficiencyState training,
                         List<FeatureAcquisition> acquisitions) {
        validateSelection(catalog);
        var first = levels.entries().getFirst();
        if (!first.characterClass().equals(startingClass) ||
                startingSubclass.isPresent() && !startingSubclass.equals(first.subclass())) {
            throw new IllegalArgumentException("Starting allocation does not match saved origin");
        }
        Set<DefinitionRef> originLanguages = languages(catalog);
        Set<DefinitionRef> originFeatures = originFeatureRefs(catalog);
        for (var grant : training.grants()) {
            var source = grant.source();
            boolean valid = switch (source.phase()) {
                case BACKGROUND -> source.owner().equals(background);
                case SPECIES -> source.owner().equals(species);
                case LINEAGE -> lineage.filter(source.owner()::equals).isPresent();
                case ORIGIN_LANGUAGE -> originLanguages.contains(source.owner());
                case FEATURE -> source.milestone().isPresent() || originFeatures.contains(source.owner());
                case CLASS_START -> source.owner().equals(startingClass)
                        && validStartingClassGrant(catalog, grant);
                case MULTICLASS -> true; // Existing ProficiencyState validation checks allocation.
            };
            if (!valid) throw new IllegalArgumentException("Saved proficiency source does not match character origin");
        }
        var cls = catalog.require(startingClass, ClassDefinition.class);
        var bg = catalog.require(background, BackgroundDefinition.class);
        Set<DefinitionRef> classTargets = new HashSet<>(initialClassSkills);
        cls.savingThrows().forEach(a -> classTargets.add(OfficialTrainingCatalog.savingThrowRef(a)));
        for (var target : classTargets) requireInitial(training, Phase.CLASS_START, startingClass, target);
        for (var target : bg.fixedSkills()) requireInitial(training, Phase.BACKGROUND, background, target);
        for (var language : originLanguages) requireInitial(training, Phase.ORIGIN_LANGUAGE, language, language);

        // A newly finalized character records all its starting class/subclass
        // milestones, rather than pretending declared feature headers are granted.
        Set<FeatureAcquisition.Milestone> startingGrants = new HashSet<>();
        cls.declaredFeaturesByLevel().getOrDefault(1, Set.of()).forEach(f ->
                startingGrants.add(new FeatureAcquisition.Milestone(startingClass, 1, f)));
        startingSubclass.ifPresent(sub -> catalog.require(sub, SubclassDefinition.class)
                .declaredFeaturesByLevel().getOrDefault(1, Set.of()).forEach(f ->
                        startingGrants.add(new FeatureAcquisition.Milestone(sub, 1, f))));
        startingGrants.addAll(originFeatGrants(catalog).keySet());
        Set<FeatureAcquisition.Milestone> acquired = new HashSet<>();
        acquisitions.forEach(acquisition -> acquired.add(acquisition.milestone()));
        if (!acquired.containsAll(startingGrants)) throw new IllegalArgumentException("Missing starting feature acquisition");
    }

    private boolean validStartingClassGrant(CharacterCatalog catalog, ProficiencyState.Grant grant) {
        var cls = catalog.require(startingClass, ClassDefinition.class);
        if (grant.rank() == ProficiencyRank.PROFICIENT &&
                (initialClassSkills.contains(grant.target()) || cls.savingThrows().stream()
                        .anyMatch(a -> OfficialTrainingCatalog.savingThrowRef(a).equals(grant.target())))) return true;
        return catalog.trainingProfile(startingClass, Phase.CLASS_START).map(profile ->
                profile.fixed().get(grant.target()) == grant.rank() ||
                        profile.choices().stream().anyMatch(c -> c.rank() == grant.rank()
                                && c.candidates(catalog).contains(grant.target()))).orElse(false);
    }

    private static void requireInitial(ProficiencyState training, Phase phase, DefinitionRef owner, DefinitionRef target) {
        if (training.grants().stream().noneMatch(g -> g.source().phase() == phase && g.source().owner().equals(owner)
                && g.target().equals(target) && g.rank() == ProficiencyRank.PROFICIENT)) {
            throw new IllegalArgumentException("Missing origin proficiency grant");
        }
    }
}
