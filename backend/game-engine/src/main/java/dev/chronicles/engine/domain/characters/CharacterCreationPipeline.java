package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.dice.RollResult;
import dev.chronicles.engine.domain.inventory.Inventory;
import java.util.*;

/** Level-one assembly. The application must authorize the creation session,
 * assign the character UUID, pin the catalog and consume any trusted rolled
 * ability results exactly once. Missing subsystem rules cannot be waived.
 */
public final class CharacterCreationPipeline {
    private CharacterCreationPipeline() {}

    public enum BlockerCode {
        ORIGIN_FEATURE, ORIGIN_FEAT, FEATURE_GRANT, STARTING_EQUIPMENT,
        NUMERIC_PROGRESSION, NUMERIC_METRIC, STARTING_RESOURCE, SPELL_SELECTION, ORDERED_GRANTS
    }

    public record Blocker(BlockerCode code, DefinitionRef owner, String reason) {
        public Blocker {
            Objects.requireNonNull(code, "code");
            Objects.requireNonNull(owner, "owner");
            Objects.requireNonNull(reason, "reason");
        }
    }

    /** Read-only readiness preview, never a playable character and never authorization to commit. */
    public record Preview(CharacterOrigin origin, ProficiencySystem.CreationPreview proficiency,
                          ClassLevels startingLevels, Map<Milestone, FeatureGrantRule> featureGrants,
                          List<Blocker> blockers) {
        public Preview {
            Objects.requireNonNull(origin, "origin");
            Objects.requireNonNull(proficiency, "proficiency");
            Objects.requireNonNull(startingLevels, "startingLevels");
            featureGrants = Map.copyOf(featureGrants);
            blockers = List.copyOf(blockers);
        }
        /** Whether engine subsystem support exists, not whether player choices have been submitted. */
        public boolean supported() { return blockers.isEmpty(); }
        public List<Milestone> orderedGrantCandidates() { return FeatureAdvancement.orderedGrantCandidates(featureGrants); }
        public boolean requiresGrantOrder() { return FeatureAdvancement.requiresGrantOrder(featureGrants); }
    }

    /** Player choices; no authoritative HP, XP, resources, grants, inventory or catalog definitions. */
    public record Request(CharacterCreation.Draft draft, CharacterProfile profile,
                          Map<DefinitionRef, List<DefinitionRef>> trainingSelections,
                          Map<Milestone, Selection> featureSelections,List<Milestone> grantOrder) {
        public Request(CharacterCreation.Draft draft, CharacterProfile profile,
                       Map<DefinitionRef,List<DefinitionRef>> trainingSelections,Map<Milestone,Selection> featureSelections) {
            this(draft,profile,trainingSelections,featureSelections,List.of());
        }
        public Request {
            Objects.requireNonNull(draft, "draft");
            Objects.requireNonNull(profile, "profile");
            Map<DefinitionRef, List<DefinitionRef>> trainingCopy = new HashMap<>();
            Map.copyOf(trainingSelections).forEach((key, value) -> trainingCopy.put(key, List.copyOf(value)));
            trainingSelections = Map.copyOf(trainingCopy);
            featureSelections = Map.copyOf(featureSelections);
            grantOrder = List.copyOf(grantOrder);
        }
    }

    public static Preview preview(Campaign campaign, CharacterCatalog catalog, CharacterCreation.Draft draft,
                                  List<RollResult> trustedRolls, Optional<CustomProgression> progression) {
        var training = ProficiencySystem.previewCreation(campaign, catalog, draft, trustedRolls, progression);
        var origin = CharacterOrigin.fromDraft(catalog, draft);
        var levels = ClassLevels.start(catalog, origin.startingClass(), origin.startingSubclass());
        List<Blocker> blockers = new ArrayList<>();
        Map<Milestone, FeatureGrantRule> grants = new LinkedHashMap<>();

        ClassDefinition cls = catalog.require(origin.startingClass(), ClassDefinition.class);
        collectGrants(catalog, cls.ref(), cls.declaredFeaturesByLevel().getOrDefault(1, Set.of()), grants, blockers);
        origin.startingSubclass().ifPresent(ref -> {
            var sub = catalog.require(ref, SubclassDefinition.class);
            collectGrants(catalog, ref, sub.declaredFeaturesByLevel().getOrDefault(1, Set.of()), grants, blockers);
        });
        var originGrants = origin.originFeatGrants(catalog);
        grants.putAll(originGrants);
        Set<DefinitionRef> handled = new HashSet<>();
        for (var entry : originGrants.entrySet()) {
            handled.add(entry.getKey().feature());
            var fixed = entry.getValue().featGrant().orElseThrow().fixedFeat();
            fixed.ifPresent(ref -> {
                var definition = catalog.require(ref,FeatureDefinition.class);
                if (definition.featRule().flatMap(FeatRule::benefit).isEmpty())
                    blockers.add(new Blocker(BlockerCode.ORIGIN_FEAT,ref,
                            "Origin feat requires explicit acquisition/execution resolution: "+definition.name()));
            });
        }
        for (var feature : ordered(origin.originFeatureRefs(catalog))) {
            if (handled.contains(feature)) continue;
            var definition = catalog.require(feature,FeatureDefinition.class);
            blockers.add(new Blocker(BlockerCode.ORIGIN_FEATURE,feature,
                    "Origin feature requires explicit acquisition/execution resolution: "+definition.name()));
        }
        for (var owner : List.of(origin.startingClass(), origin.background())) {
            if (catalog.emptyStartingEquipment(owner).isEmpty()) {
                blockers.add(new Blocker(BlockerCode.STARTING_EQUIPMENT, owner,
                        "Starting items and currency require Inventory System resolution"));
            }
        }
        if (cls.numericProgression().isEmpty()) {
            blockers.add(new Blocker(BlockerCode.NUMERIC_PROGRESSION, cls.ref(), "Missing class numeric progression"));
        } else {
            checkNumeric(catalog, cls.ref(), cls.numericProgression().orElseThrow().at(1), training.base().abilities(), blockers);
            origin.startingSubclass().ifPresent(ref -> catalog.require(ref, SubclassDefinition.class).numericProgression()
                    .ifPresent(table -> checkNumeric(catalog, ref, table.at(1), training.base().abilities(), blockers)));
            var capacity = CharacterCapacity.project(campaign, catalog, levels, training.base().abilities());
            if (capacity.classes().getFirst().spellcasting().isPresent()) {
                blockers.add(new Blocker(BlockerCode.SPELL_SELECTION, cls.ref(), "Starting spell choices require Magic System resolution"));
            }
        }
        return new Preview(origin, training, levels, grants, blockers);
    }

    /** Inspect a milestone from a freshly validated creation draft, not a client-supplied grant. */
    public static FeatPreview.Result previewFeats(Campaign campaign,CharacterCatalog catalog,CharacterCreation.Draft draft,
                                                  List<RollResult> trustedRolls,Optional<CustomProgression> progression,
                                                  FeatPreview.Request request) {
        var preview = preview(campaign,catalog,draft,trustedRolls,progression);
        var training = ProficiencySystem.resolve(catalog,preview.proficiency().initial(),
                preview.proficiency().requests(),request.baseTrainingSelections());
        return FeatPreview.inspect(campaign,catalog,preview.featureGrants(),preview.startingLevels(),
                preview.proficiency().base().abilities(),training,List.of(),request,
                preview.blockers().stream().map(b -> b.code()+": "+b.reason()).toList());
    }

    /**
     * Recompute readiness and all mandatory selections rather than trusting a preview.
     * Supported current path is deliberately narrow: explicitly approved custom
     * origins, class/background empty-starting-loadout policies and supported grants.
     * Official creation must await its actual mandatory subsystem resolutions.
     * Returns a new runtime entity only after every validation succeeds.
     */
    public static CharacterState create(Campaign campaign, CharacterCatalog catalog, UUID assignedCharacterId,
                                        Request request, List<RollResult> trustedRolls,
                                        Optional<CustomProgression> progression) {
        Objects.requireNonNull(assignedCharacterId, "assignedCharacterId");
        Objects.requireNonNull(request, "request");
        var preview = preview(campaign, catalog, request.draft(), trustedRolls, progression);
        if (!preview.supported()) {
            throw new IllegalArgumentException("Unresolved character creation requirements: " + preview.blockers());
        }
        var proficiency = ProficiencySystem.resolve(catalog, preview.proficiency().initial(),
                preview.proficiency().requests(), request.trainingSelections());
        var grants = FeatureAdvancement.resolveGrants(campaign,catalog,preview.featureGrants(),preview.startingLevels(),preview.proficiency().base().abilities(),
                proficiency,List.of(),request.featureSelections(),request.grantOrder());

        var cls = catalog.require(preview.origin().startingClass(), ClassDefinition.class);
        int hp = Math.max(1, Math.addExact(cls.hitDieSides(),
                CharacterStatistics.abilityModifier(grants.abilities(), Ability.CONSTITUTION)));
        Map<DefinitionRef,Integer> capacities = CharacterCapacity.managedResources(campaign, catalog,
                preview.startingLevels(), grants.abilities());
        Map<DefinitionRef,Integer> initial = new HashMap<>(capacities);
        applyStartingResourcePolicy(catalog, cls.ref(), capacities, initial);
        preview.origin().startingSubclass().ifPresent(ref -> applyStartingResourcePolicy(catalog, ref, capacities, initial));
        List<ResourcePoolSnapshot> resources = capacities.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(DefinitionRef::id).thenComparingInt(DefinitionRef::revision)))
                .map(e -> new ResourcePoolSnapshot(e.getKey(), e.getValue(), initial.get(e.getKey()))).toList();

        // Empty inventory is only possible because both custom loadout policies were resolved above.
        var character = new PlayerCharacter(assignedCharacterId, campaign.id(), request.profile().displayName(),
                grants.abilities(), new HitPoints(hp, hp, 0), new CharacterProgression(1, 0),
                new Inventory(campaign.id(), List.of()));
        var snapshot = new CharacterRuntimeSnapshot(character, resources, Optional.of(preview.startingLevels()),
                grants.acquisitions(), grants.proficiencies(), request.profile(), Optional.of(preview.origin()));
        return CharacterState.restore(campaign, snapshot, progression, catalog);
    }

    private static void collectGrants(CharacterCatalog catalog, DefinitionRef owner, Set<DefinitionRef> features,
                                      Map<Milestone, FeatureGrantRule> grants, List<Blocker> blockers) {
        for (var feature : ordered(features)) {
            var definition = catalog.require(feature, FeatureDefinition.class);
            if (definition.grantRule().isEmpty()) {
                blockers.add(new Blocker(BlockerCode.FEATURE_GRANT, feature, "Unresolved starting feature: " + definition.name()));
            } else grants.put(new Milestone(owner, 1, feature), definition.grantRule().orElseThrow());
        }
    }

    private static void checkNumeric(CharacterCatalog catalog, DefinitionRef owner, ClassNumericProgression.Row row,
                                     AbilityScores abilities, List<Blocker> blockers) {
        List<String> reasons = new ArrayList<>();
        FeatureAdvancement.checkNumeric(catalog, owner, Optional.empty(), row, abilities, reasons);
        for (String reason : reasons) blockers.add(new Blocker(BlockerCode.NUMERIC_METRIC, owner, reason));
        if (catalog.sourceOf(owner) == CharacterCatalog.Source.CAMPAIGN_CUSTOM && !row.resourceKeys().isEmpty()
                && catalog.startingResourcePolicy(owner).isEmpty()) {
            blockers.add(new Blocker(BlockerCode.STARTING_RESOURCE, owner, "Missing explicit custom starting resource balance policy"));
        }
    }

    private static void applyStartingResourcePolicy(CharacterCatalog catalog, DefinitionRef owner,
                                                    Map<DefinitionRef,Integer> capacities, Map<DefinitionRef,Integer> initial) {
        catalog.startingResourcePolicy(owner).ifPresent(policy -> policy.balances().forEach((key,balance) -> {
            var ref = CharacterCapacity.metricResourceRef(owner,key);
            Integer capacity = capacities.get(ref);
            if (capacity == null) throw new IllegalArgumentException("Unknown initial resource capacity");
            initial.put(ref, balance.resolve(capacity));
        }));
    }

    private static List<DefinitionRef> ordered(Set<DefinitionRef> refs) {
        return refs.stream().sorted(Comparator.comparing(DefinitionRef::id).thenComparingInt(DefinitionRef::revision)).toList();
    }
}
