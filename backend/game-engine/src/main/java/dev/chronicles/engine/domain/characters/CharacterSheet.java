package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.characters.CharacterDefinition.Size;
import dev.chronicles.engine.domain.characters.ClassNumericProgression.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.dice.*;
import dev.chronicles.engine.domain.inventory.Inventory;
import java.util.*;

/**
 * Immutable internal read projection of one runtime state. Not a canonical save,
 * command DTO or authorization boundary. The full profile can contain private
 * narrative information; applications must create permitted audience-specific DTOs.
 */
public record CharacterSheet(UUID id, UUID campaignId, CharacterProfile profile, Optional<OriginView> origin,
                             Coverage coverage, ProgressionView progression, HitPoints hitPoints,
                             List<AbilityView> abilities, List<SkillView> skills, List<TrainingView> training,
                             List<ReferenceView> languages, List<ClassView> classes, List<FeatureView> acquiredFeatures,
                             List<ResourceView> resources, Optional<SpellCapacityView> spellCapacity,
                             Inventory inventory, OptionalInt basePassivePerception,
                             int baseDexterityInitiativeBonus, Optional<MovementView> walkingSpeed,
                             OptionalInt armorClass) {
    public enum Coverage { LEGACY_UNALLOCATED, LEGACY_PARTIAL, ORIGIN_RECORDED }
    public enum ResourceKind { HIT_DICE, ORDINARY_SLOT, PACT_SLOT, CLASS_METRIC, SUBCLASS_METRIC, OTHER }

    public record ReferenceView(DefinitionRef ref, String name) {
        public ReferenceView {
            Objects.requireNonNull(ref, "ref");
            Objects.requireNonNull(name, "name");
        }
    }
    public record ProgressionView(int level, long experience, int proficiencyBonus, int maximumLevel,
                                  long currentLevelThreshold, OptionalLong nextLevelThreshold,
                                  OptionalLong experienceUntilNextLevel, boolean eligibleForNextLevel) {}
    public record OriginView(ReferenceView startingClass, Optional<ReferenceView> startingSubclass,
                             ReferenceView species, Size size, ReferenceView background, Optional<ReferenceView> lineage,
                             Optional<Ability> lineageSpellcastingAbility, List<ReferenceView> originLanguages,
                             List<ReferenceView> declaredOriginFeatures) {
        public OriginView {
            originLanguages = List.copyOf(originLanguages);
            declaredOriginFeatures = List.copyOf(declaredOriginFeatures);
        }
    }
    /** Fixed modifier and extra dice for the provided facts/default ability, not a resolved roll. */
    public record RollView(int baseFixedBonus, int contextualFixedBonus, RollMode mode, List<DiceTerm> extraDice) {
        public RollView { extraDice = List.copyOf(extraDice); }
    }
    /** An empty rank means unknown legacy training, not NONE. */
    public record AbilityView(Ability ability, int baseScore, int baseModifier,
                              int effectiveScore, int effectiveModifier,
                              Optional<ProficiencyRank> savingThrowRank, Optional<RollView> savingThrow) {}
    public record SkillView(ReferenceView skill, Ability defaultAbility, Optional<ProficiencyRank> rank,
                            Optional<RollView> check) {}
    public record TrainingView(ReferenceView definition, TrainingDefinition.Kind kind, ProficiencyRank rank) {}
    public record ClassView(ReferenceView characterClass, int level, Optional<ReferenceView> subclass,
                            Map<String,Integer> classMetrics, Map<String,Integer> subclassMetrics,
                            Optional<Casting> castingCapacity) {
        public ClassView {
            classMetrics = Map.copyOf(classMetrics);
            subclassMetrics = Map.copyOf(subclassMetrics);
        }
    }
    /** Acquired right/selection, not a declaration that its full action is implemented. */
    public record FeatureView(ReferenceView feature, ReferenceView owner, int classLevel,
                              FeatureAcquisition.Selection selection, Optional<ReferenceView> selectedFeat) {
        public FeatureView(ReferenceView feature,ReferenceView owner,int classLevel,FeatureAcquisition.Selection selection) {
            this(feature,owner,classLevel,selection,Optional.empty());
        }
        public FeatureView { Objects.requireNonNull(selectedFeat); }
    }
    public record ResourceView(ResourcePoolSnapshot balance, ResourceKind kind, Optional<ReferenceView> owner,
                               Optional<String> metricKey, OptionalInt spellRank, OptionalInt hitDieSides) {}
    /** Spell slot capacity, not a list of learned, prepared or available-to-cast spells. */
    public record SpellCapacityView(SpellSlots ordinary, Map<DefinitionRef,PactSlots> pact) {
        public SpellCapacityView { pact = Map.copyOf(pact); }
    }
    public record MovementView(int baseFeet, int contextualFeet) {}
    /** Reduced projection without backstory, personal notes or combat state.
     * Even this summary requires application-level visibility checks.
     */
    public record Summary(UUID id, UUID campaignId, String displayName, int level, List<ReferenceView> classes,
                          Optional<ReferenceView> species, Optional<UUID> portraitMediaId) {
        public Summary { classes = List.copyOf(classes); }
    }

    public CharacterSheet {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaignId, "campaignId");
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(coverage, "coverage");
        Objects.requireNonNull(progression, "progression");
        Objects.requireNonNull(hitPoints, "hitPoints");
        abilities = List.copyOf(abilities);
        skills = List.copyOf(skills);
        training = List.copyOf(training);
        languages = List.copyOf(languages);
        classes = List.copyOf(classes);
        acquiredFeatures = List.copyOf(acquiredFeatures);
        resources = List.copyOf(resources);
        Objects.requireNonNull(spellCapacity, "spellCapacity");
        Objects.requireNonNull(inventory, "inventory");
        Objects.requireNonNull(basePassivePerception, "basePassivePerception");
        Objects.requireNonNull(walkingSpeed, "walkingSpeed");
        Objects.requireNonNull(armorClass, "armorClass");
    }

    public Summary summary() {
        return new Summary(id, campaignId, profile.displayName(), progression.level(),
                classes.stream().map(ClassView::characterClass).toList(), origin.map(OriginView::species),
                profile.portraitMediaId());
    }
}
