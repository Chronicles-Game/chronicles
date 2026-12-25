package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.Objects;
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.ClassDefinition;
import dev.chronicles.engine.domain.characters.ClassNumericProgression.Row;

/**
 * Stable, controlled mutable runtime character. PlayerCharacter remains the immutable
 * snapshot for deliberate persistence/read projection. No snapshots are retained here.
 * The application must serialize authorized operations and coordinate transactions.
 * Never deserialize player/AI requests into this class or its trusted restore input.
 */
public final class CharacterState {
    private final UUID id;
    private final UUID campaignId;
    private CharacterProfile profile;
    private AbilityScores abilities;
    private final Inventory inventory;
    private final ProgressionRules progressionRules;
    private CharacterResources resources;
    private int level;
    private int maximumHp;
    private Optional<ClassLevels> classLevels = Optional.empty();
    private Optional<CharacterOrigin> origin = Optional.empty();
    private List<FeatureAcquisition> featureAcquisitions = List.of();
    private ProficiencyState proficiencies = ProficiencyState.empty();
    private Campaign campaign;
    private CharacterCatalog catalog;
    private Optional<CustomProgression> customProgression = Optional.empty();
    private int currentHp;
    private int temporaryHp;
    private long experiencePoints;

    private CharacterState(PlayerCharacter snapshot, ProgressionRules progressionRules, List<ResourcePoolSnapshot> resourceSnapshots,
                           CharacterProfile profile) {
        id = snapshot.id();
        campaignId = snapshot.campaignId();
        this.profile = Objects.requireNonNull(profile, "profile");
        abilities = snapshot.abilities();
        inventory = snapshot.inventory();
        this.progressionRules = progressionRules;
        resources = new CharacterResources(resourceSnapshots);
        level = snapshot.progression().level();
        experiencePoints = snapshot.progression().experiencePoints();
        maximumHp = snapshot.hitPoints().maximum();
        currentHp = snapshot.hitPoints().current();
        temporaryHp = snapshot.hitPoints().temporary();
        if (experiencePoints < progressionRules.xpForLevel(level)) {
            throw new IllegalArgumentException("Experience below current level threshold");
        }
    }

    public static CharacterState restore(Campaign campaign, PlayerCharacter snapshot,
                                         Optional<CustomProgression> customProgression) {
        return restore(campaign, new CharacterRuntimeSnapshot(snapshot, List.of()), customProgression);
    }

    public static CharacterState restore(Campaign campaign, CharacterRuntimeSnapshot snapshot,
                                         Optional<CustomProgression> customProgression) {
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(campaign, "campaign").validateCharacter(snapshot.character());
        if (snapshot.classLevels().isPresent()) throw new IllegalArgumentException("Class allocation requires a pinned catalog");
        CharacterState state = new CharacterState(snapshot.character(),
                ProgressionRules.resolve(campaign.settings(), customProgression), snapshot.resources(), snapshot.profile());
        state.campaign = campaign;
        state.customProgression = customProgression;
        return state;
    }

    /** Restore allocated runtime state using the trusted campaign catalog and explicit saved balances. */
    public static CharacterState restore(Campaign campaign,CharacterRuntimeSnapshot snapshot,
                                         Optional<CustomProgression> customProgression,CharacterCatalog catalog) {
        Objects.requireNonNull(snapshot,"snapshot");
        Objects.requireNonNull(catalog,"catalog").validateScope(campaign);
        campaign.validateCharacter(snapshot.character());
        ClassLevels levels = snapshot.classLevels().orElseThrow(() -> new IllegalArgumentException("Missing class allocation"));
        levels.validate(catalog,snapshot.character().progression().level());
        CharacterState state = new CharacterState(snapshot.character(),
                ProgressionRules.resolve(campaign.settings(),customProgression),snapshot.resources(),snapshot.profile());
        state.resources.requireManagedCapacities(CharacterCapacity.managedResources(campaign,catalog,levels,state.abilities));
        FeatureAdvancement.validateSaved(catalog,levels,snapshot.featureAcquisitions(),snapshot.origin(),snapshot.proficiencies());
        snapshot.proficiencies().validateRuntime(catalog,levels,snapshot.featureAcquisitions());
        snapshot.origin().ifPresent(value -> value.validateRuntime(catalog, levels,
                snapshot.proficiencies(), snapshot.featureAcquisitions()));
        state.origin = snapshot.origin();
        state.proficiencies = snapshot.proficiencies();
        state.featureAcquisitions = snapshot.featureAcquisitions();
        state.classLevels = Optional.of(levels);
        state.campaign = campaign;
        state.catalog = catalog;
        state.customProgression = customProgression;
        return state;
    }

    public Optional<ClassLevels> classLevels() { return classLevels; }
    public Optional<CharacterOrigin> origin() { return origin; }

    // Internal read projection uses the same pinned rules, not a caller-selected alternate catalog.
    Campaign projectionCampaign() { return campaign; }
    Optional<CharacterCatalog> projectionCatalog() { return Optional.ofNullable(catalog); }
    ProgressionRules projectionProgression() { return progressionRules; }

    /** Distinct rights; repeated advancement occurrences do not stack actions. */
    public Set<DefinitionRef> acquiredFeatureRefs() {
        return featureAcquisitions.stream().map(a -> a.milestone().feature()).collect(Collectors.toUnmodifiableSet());
    }

    public Set<DefinitionRef> acquiredFeatRefs() {
        return catalog==null ? Set.of() : FeatAcquisitionService.acquiredFeatRefs(catalog,featureAcquisitions);
    }

    public List<FeatureAcquisition> featureAcquisitions() { return featureAcquisitions; }
    public ProficiencyState proficiencies() { return proficiencies; }

    /** Inspect requirements against the actual current state; not a feat award.
     * Creation/advancement separately resolves the authorized grant and all choices/effects.
     */
    public FeatEligibility.Assessment previewFeatRequirements(DefinitionRef featRef) {
        ClassLevels current = classLevels.orElseThrow(() -> new IllegalArgumentException("Missing trusted class allocation"));
        return FeatEligibility.inspect(campaign,catalog,featRef,
                new FeatEligibility.Context(current,abilities,proficiencies,FeatAcquisitionService.allRefs(catalog,featureAcquisitions)));
    }

    /** Read-only view: no level, resources, features or HP are changed. */
    public FeatureAdvancement.Preview previewAdvancement(DefinitionRef targetClass,Optional<DefinitionRef> subclass) {
        ClassLevels current = classLevels.orElseThrow(() -> new IllegalArgumentException("Missing trusted class allocation"));
        var preview = FeatureAdvancement.preview(campaign,catalog,snapshot(),current,targetClass,subclass,customProgression);
        if (proficiencies.grants().isEmpty() && preview.trainingRequests().stream().anyMatch(r ->
                r.source().phase()==TrainingProfile.Phase.MULTICLASS)) {
            var blockers = new ArrayList<>(preview.blockers());
            blockers.add("Legacy character requires validated initial proficiency data");
            return new FeatureAdvancement.Preview(preview.plan(),preview.grants(),blockers,preview.trainingRequests());
        }
        return preview;
    }

    /** Candidate inspection for a specific authorized milestone at the proposed next level.
     * Does not advance or reserve a feat. Recompute all choices on the actual command.
     */
    public FeatPreview.Result previewFeats(int expectedLevel,DefinitionRef targetClass,Optional<DefinitionRef> subclass,
                                          FeatPreview.Request request) {
        if (expectedLevel != level) throw new IllegalArgumentException("Stale level-up request");
        var preview = previewAdvancement(targetClass,subclass);
        var training = ProficiencySystem.resolve(catalog,proficiencies,preview.trainingRequests(),request.baseTrainingSelections());
        return FeatPreview.inspect(campaign,catalog,preview.grants(),preview.plan().nextLevels(),abilities,training,
                featureAcquisitions,request,preview.blockers());
    }

    /** Authoritative command: recompute the plan and resolve all supported selections before mutation. */
    public void advance(int expectedLevel,DefinitionRef targetClass,Optional<DefinitionRef> subclass,
                        Map<Milestone,Selection> selections) {
        advance(expectedLevel,targetClass,subclass,selections,Map.of());
    }

    public void advance(int expectedLevel,DefinitionRef targetClass,Optional<DefinitionRef> subclass,
                        Map<Milestone,Selection> selections,Map<DefinitionRef,List<DefinitionRef>> trainingChoices) {
        advance(expectedLevel,targetClass,subclass,selections,trainingChoices,List.of());
    }

    /** Explicit order for multiple order-sensitive grants; the engine validates the exact permutation. */
    public void advance(int expectedLevel,DefinitionRef targetClass,Optional<DefinitionRef> subclass,
                        Map<Milestone,Selection> selections,Map<DefinitionRef,List<DefinitionRef>> trainingChoices,
                        List<Milestone> grantOrder) {
        if (expectedLevel != level) throw new IllegalArgumentException("Stale level-up request");
        var preview = previewAdvancement(targetClass,subclass);
        if (!preview.blockers().isEmpty()) throw new IllegalArgumentException(String.join("; ",preview.blockers()));
        var baseTraining = ProficiencySystem.resolve(catalog,proficiencies,preview.trainingRequests(),trainingChoices);
        var resolved = FeatureAdvancement.resolve(campaign,catalog,preview,abilities,baseTraining,featureAcquisitions,selections,grantOrder);
        var nextTraining = resolved.proficiencies();
        FeatureAdvancement.validateSaved(catalog,preview.plan().nextLevels(),resolved.acquisitions(),origin,nextTraining);
        nextTraining.validateRuntime(catalog,preview.plan().nextLevels(),resolved.acquisitions());
        commitAdvancement(preview.plan(),resolved.abilities(),resolved.acquisitions(),nextTraining);
    }

    public UUID id() { return id; }
    public UUID campaignId() { return campaignId; }

    public CharacterProfile profile() { return profile; }

    /**
     * Replace cosmetic data on the same runtime entity after application-level
     * authorization, media ownership checks and state-version validation.
     * No mechanical or historical state is changed or retained.
     */
    public void updateProfile(CharacterProfile updated) {
        profile = Objects.requireNonNull(updated, "profile");
    }
    public int currentHp() { return currentHp; }
    public int maximumHp() { return maximumHp; }
    public int temporaryHp() { return temporaryHp; }
    public int level() { return level; }
    public long experiencePoints() { return experiencePoints; }
    public int proficiencyBonus() { return progressionRules.proficiencyBonus(level); }

    /**
     * Apply already resolved damage after Combat/Damage rules. Does not resolve
     * death, damage typing, resistance, concentration or reactions.
     */
    public void applyResolvedDamage(int damage) {
        nonnegative(damage);
        int absorbed = Math.min(temporaryHp, damage);
        temporaryHp -= absorbed;
        currentHp = Math.max(0, currentHp - (damage - absorbed));
    }

    /** Numerical healing after eligibility (including life/death state) is checked. */
    public void heal(int amount) {
        nonnegative(amount);
        currentHp += Math.min(maximumHp - currentHp, amount);
    }

    /**
     * When temporary HP already exist, the authorized recipient chooses whether to
     * keep them or replace them with the offer. If none exist, apply the grant.
     */
    public void receiveTemporaryHp(int amount, boolean replaceExisting) {
        nonnegative(amount);
        if (temporaryHp == 0 || replaceExisting) temporaryHp = amount;
    }

    public void awardExperience(long amount) {
        if (amount < 0) throw new IllegalArgumentException("Negative experience award");
        experiencePoints = Math.addExact(experiencePoints, amount);
    }

    public boolean isNextLevelEligible() {
        return level < progressionRules.maximumLevel() && experiencePoints >= progressionRules.xpForLevel(level + 1);
    }

    /**
     * Restricted atomic numerical level-up for explicitly approved custom rows.
     * Does not resolve spells, feats, proficiencies, new classes or subclass grants.
     * Those choices must be handled by a complete advancement service, not skipped.
     * Caller must serialize commands; expectedLevel prevents replay of the same step.
     */
    public void advanceNumeric(int expectedLevel,DefinitionRef targetClass) {
        if (expectedLevel != level) throw new IllegalArgumentException("Stale level-up request");
        ClassLevels current = classLevels.orElseThrow(() -> new IllegalArgumentException("Missing trusted class allocation"));
        var plan = ClassAdvancement.plan(campaign,catalog,snapshot(),current,targetClass,Optional.empty(),customProgression);
        ClassLevels.Entry old = current.entries().stream().filter(e -> e.characterClass().equals(targetClass))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("New class grants require full advancement resolution"));
        ClassDefinition definition = catalog.require(targetClass,ClassDefinition.class);
        if (catalog.sourceOf(targetClass) != CharacterCatalog.Source.CAMPAIGN_CUSTOM
                || definition.subclassLevel() != 0 || !plan.declaredFeatureRefs().isEmpty()) {
            throw new IllegalArgumentException("Class or feature grants require full advancement resolution");
        }
        var table = definition.numericProgression().orElseThrow(() -> new IllegalArgumentException("Missing numeric progression"));
        Row previous = table.at(old.level());
        Row next = table.at(old.level()+1);
        if (!next.numericOnlyAdvancement() || !FeatureAdvancement.sameSpellChoices(previous.casting(),next.casting())
                || !FeatureAdvancement.nonResources(previous,abilities).equals(FeatureAdvancement.nonResources(next,abilities))) {
            throw new IllegalArgumentException("Unresolved ability, spell or feature advancement");
        }
        commitAdvancement(plan,abilities,featureAcquisitions,proficiencies);
    }

    private void commitAdvancement(ClassAdvancement.Plan plan,AbilityScores nextAbilities,List<FeatureAcquisition> nextFeatures,ProficiencyState nextTraining) {
        // All checks and potentially throwing operations precede state mutation.
        int nextLevel = plan.nextLevels().totalLevel();
        int constitutionDelta = Math.subtractExact(CharacterStatistics.abilityModifier(nextAbilities,Ability.CONSTITUTION),
                CharacterStatistics.abilityModifier(abilities,Ability.CONSTITUTION));
        int retroactive = Math.multiplyExact(constitutionDelta,nextLevel);
        int nextMaximumHp = Math.addExact(Math.addExact(maximumHp,plan.fixedBaseHpIncrease()),retroactive);
        // Preserve the HP fraction, rounded half up, after all maximum-HP changes.
        int nextCurrentHp = Math.toIntExact(((long) currentHp * nextMaximumHp + maximumHp / 2L) / maximumHp);
        Map<DefinitionRef,Integer> previousCapacities = CharacterCapacity.managedResources(campaign,catalog,classLevels.orElseThrow(),abilities);
        Map<DefinitionRef,Integer> nextCapacities = CharacterCapacity.managedResources(campaign,catalog,plan.nextLevels(),nextAbilities);
        CharacterResources nextResources = resources.expanded(previousCapacities,nextCapacities);
        Optional<ClassLevels> nextAllocation = Optional.of(plan.nextLevels());
        List<FeatureAcquisition> nextAcquisitions = List.copyOf(nextFeatures);

        // Single runtime character; no revival, automatic rest, or old-state history.
        resources = nextResources;
        abilities = nextAbilities;
        featureAcquisitions = nextAcquisitions;
        proficiencies = nextTraining;
        maximumHp = nextMaximumHp;
        currentHp = nextCurrentHp;
        classLevels = nextAllocation;
        level = nextLevel;
    }

    /** Trusted rule services determine when a resource is granted or recovered. */
    public void addResource(ResourcePoolSnapshot initial) { resources.add(initial); }
    public int resourceAvailable(DefinitionRef ref) { return resources.available(ref); }
    public void spendResource(DefinitionRef ref, int amount) { resources.spend(ref, amount); }
    public void recoverResource(DefinitionRef ref, int amount) { resources.recover(ref, amount); }

    /** Complete currently supported runtime read/persistence snapshot. */
    public CharacterRuntimeSnapshot runtimeSnapshot() {
        return new CharacterRuntimeSnapshot(snapshot(), resources.snapshot(),classLevels,featureAcquisitions,proficiencies,profile,origin);
    }

    /** Base CHR-03-01 projection only; use runtimeSnapshot() to persist resources, profile and origin.
     * Create only at an explicit boundary; mutations do not call this. */
    public PlayerCharacter snapshot() {
        return new PlayerCharacter(id, campaignId, profile.displayName(), abilities, new HitPoints(maximumHp, currentHp, temporaryHp),
                new CharacterProgression(level, experiencePoints), inventory);
    }

    private static void nonnegative(int amount) {
        if (amount < 0) throw new IllegalArgumentException("Negative amount");
    }
}
