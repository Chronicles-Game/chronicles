package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.modifiers.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterSheet.*;

/** Pure projection. Application must serialize reads with authorized
 * character operations and control who may see the resulting data.
 */
public final class CharacterSheetProjector {
    private CharacterSheetProjector() {}

    public static CharacterSheet project(CharacterState state) {
        return project(state, Set.of(), List.of());
    }

    /** Facts and bundles are resolved by trusted owning rule services. No dice
     * are rolled and no modifier is applied to runtime HP/resources/base scores.
     */
    public static CharacterSheet project(CharacterState state, Set<String> facts,
                                         Collection<ModifierBundle> bundles) {
        Objects.requireNonNull(state, "state");
        var snapshot = state.runtimeSnapshot();
        var character = snapshot.character();
        var campaign = state.projectionCampaign();
        var catalog = state.projectionCatalog();
        var rules = state.projectionProgression();
        var context = new ModifierContext(campaign, character.id(), facts);
        List<ModifierBundle> active = List.copyOf(bundles);
        var p = character.progression();
        int pb = rules.proficiencyBonus(p.level());
        OptionalLong next = p.level() < rules.maximumLevel() ? OptionalLong.of(rules.xpForLevel(p.level()+1)) : OptionalLong.empty();
        OptionalLong remaining = next.isPresent() ? OptionalLong.of(Math.max(0, next.getAsLong()-p.experiencePoints())) : OptionalLong.empty();
        var progress = new ProgressionView(p.level(), p.experiencePoints(), pb, rules.maximumLevel(),
                rules.xpForLevel(p.level()), next, remaining, remaining.isPresent() && remaining.getAsLong()==0);
        Coverage coverage = snapshot.origin().isPresent() ? Coverage.ORIGIN_RECORDED
                : snapshot.classLevels().isPresent() ? Coverage.LEGACY_PARTIAL : Coverage.LEGACY_UNALLOCATED;
        boolean recordedOrigin = coverage == Coverage.ORIGIN_RECORDED;

        List<AbilityView> abilities = new ArrayList<>();
        for (Ability ability : Ability.values()) {
            int base = ability.score(character.abilities());
            int effective = CharacterStatistics.effectiveAbilityScore(character.abilities(), ability, context, active);
            Optional<ProficiencyRank> rank = catalog.flatMap(cat -> rank(snapshot.proficiencies(), cat,
                    OfficialTrainingCatalog.savingThrowRef(ability), recordedOrigin));
            var save = rank.map(r -> roll(character.abilities(), ability, pb, r, context,
                    Set.of(ModifierTarget.SAVING_THROW, ModifierTarget.savingThrow(ability)), active));
            abilities.add(new AbilityView(ability, base, CharacterStatistics.abilityModifier(character.abilities(), ability),
                    effective, Math.floorDiv(effective-10,2), rank, save));
        }

        List<SkillView> skills = new ArrayList<>();
        List<TrainingView> training = new ArrayList<>();
        List<ReferenceView> languages = new ArrayList<>();
        List<ClassView> classes = new ArrayList<>();
        List<FeatureView> features = new ArrayList<>();
        OptionalInt passive = OptionalInt.empty();
        Optional<OriginView> origin = Optional.empty();
        Optional<MovementView> speed = Optional.empty();
        Optional<SpellCapacityView> spellCapacity = Optional.empty();
        Map<DefinitionRef, ResourceDescriptor> descriptors = new HashMap<>();

        if (catalog.isPresent()) {
            CharacterCatalog cat = catalog.get();
            cat.validateScope(campaign);
            for (var skill : ordered(cat,cat.definitions(SkillDefinition.class))) {
                var rank = rank(snapshot.proficiencies(),cat,skill.ref(),recordedOrigin);
                var check = rank.map(r -> roll(character.abilities(),skill.usualAbility(),pb,r,context,
                        Set.of(ModifierTarget.ABILITY_CHECK, ModifierTarget.abilityCheck(skill.usualAbility()),
                                ModifierTarget.skill(skill.ref())),active));
                skills.add(new SkillView(view(cat,skill),skill.usualAbility(),rank,check));
            }
            for (var definition : ordered(cat,cat.definitions(TrainingDefinition.class))) {
                if (definition.kind()==TrainingDefinition.Kind.SAVING_THROW
                        || definition.kind()==TrainingDefinition.Kind.TOOL_GROUP) continue;
                var rank = snapshot.proficiencies().rank(cat,definition.ref());
                if (rank != ProficiencyRank.NONE) training.add(new TrainingView(view(cat,definition),definition.kind(),rank));
            }
            for (var language : ordered(cat,cat.definitions(LanguageDefinition.class))) {
                if (snapshot.proficiencies().knowsLanguage(cat,language.ref())) languages.add(view(cat,language));
            }

            var perception = rank(snapshot.proficiencies(),cat,SrdCharacterCatalog.ref("skill","Perception"),recordedOrigin);
            if (perception.isPresent()) passive = OptionalInt.of(
                    CharacterStatistics.passivePerception(character.abilities(),pb,perception.get()));

            if (snapshot.origin().isPresent()) {
                var selected = snapshot.origin().orElseThrow();
                origin = Optional.of(new OriginView(view(cat,cat.require(selected.startingClass(),ClassDefinition.class)),
                        selected.startingSubclass().map(ref -> view(cat,cat.require(ref,SubclassDefinition.class))),
                        view(cat,cat.require(selected.species(),SpeciesDefinition.class)),selected.size(),
                        view(cat,cat.require(selected.background(),BackgroundDefinition.class)),
                        selected.lineage().map(ref -> view(cat,cat.require(ref,LineageDefinition.class))),
                        selected.lineageSpellcastingAbility(),views(cat,selected.languages(cat)),
                        views(cat,selected.originFeatureRefs(cat))));
                int baseSpeed = selected.baseSpeedFeet(cat);
                int effectiveSpeed = ModifierResolver.resolve(context,baseSpeed,Set.of(ModifierTarget.WALK_SPEED),active).value();
                if (effectiveSpeed < 0) throw new IllegalArgumentException("Negative speed requires owning movement rule resolution");
                speed = Optional.of(new MovementView(baseSpeed,effectiveSpeed));
            }

            var capacity = CharacterCapacity.project(campaign,cat,snapshot.classLevels().orElseThrow(),character.abilities());
            for (var cls : capacity.classes()) {
                var definition = cat.require(cls.entry().characterClass(),ClassDefinition.class);
                var classView = view(cat,definition);
                var subView = cls.entry().subclass().map(ref -> view(cat,cat.require(ref,SubclassDefinition.class)));
                classes.add(new ClassView(classView,cls.entry().level(),subView,cls.classValues(),
                        cls.subclassValues(),cls.spellcasting()));
                descriptors.put(CharacterCapacity.hitDiceResourceRef(definition.ref()),
                        new ResourceDescriptor(ResourceKind.HIT_DICE,Optional.of(classView),Optional.empty(),
                                OptionalInt.empty(),OptionalInt.of(definition.hitDieSides())));
                metricDescriptors(descriptors,classView,definition.numericProgression().orElseThrow().at(cls.entry().level()),
                        ResourceKind.CLASS_METRIC);
                cls.entry().subclass().ifPresent(ref -> cat.require(ref,SubclassDefinition.class).numericProgression()
                        .ifPresent(table -> metricDescriptors(descriptors,subView.orElseThrow(),table.at(cls.entry().level()),
                                ResourceKind.SUBCLASS_METRIC)));
            }
            for (var entry : capacity.ordinarySlots().counts().entrySet()) {
                descriptors.put(CharacterCapacity.ordinarySlotResourceRef(entry.getKey()),
                        new ResourceDescriptor(ResourceKind.ORDINARY_SLOT,Optional.empty(),Optional.empty(),
                                OptionalInt.of(entry.getKey()),OptionalInt.empty()));
            }
            capacity.pactSlots().forEach((owner,slots) -> descriptors.put(CharacterCapacity.pactResourceRef(owner),
                    new ResourceDescriptor(ResourceKind.PACT_SLOT,Optional.of(view(cat,cat.require(owner,ClassDefinition.class))),
                            Optional.empty(),OptionalInt.of(slots.level()),OptionalInt.empty())));
            spellCapacity = Optional.of(new SpellCapacityView(capacity.ordinarySlots(),capacity.pactSlots()));

            for (var acquisition : snapshot.featureAcquisitions()) {
                var milestone = acquisition.milestone();
                features.add(new FeatureView(view(cat,cat.require(milestone.feature(),FeatureDefinition.class)),
                        view(cat,cat.require(milestone.owner(),CharacterDefinition.class)),milestone.classLevel(),acquisition.selection(),
                        FeatAcquisitionService.acquiredFeatRef(cat,acquisition).map(ref -> view(cat,cat.require(ref,FeatureDefinition.class)))));
            }
        }

        List<ResourceView> resources = snapshot.resources().stream()
                .sorted(Comparator.comparing(pool -> pool.ref().id()))
                .map(pool -> descriptors.getOrDefault(pool.ref(),ResourceDescriptor.UNKNOWN).view(pool)).toList();
        return new CharacterSheet(character.id(),character.campaignId(),snapshot.profile(),origin,coverage,progress,
                character.hitPoints(),abilities,skills,training,languages,classes,features,resources,spellCapacity,
                character.inventory(),passive,CharacterStatistics.abilityModifier(character.abilities(),Ability.DEXTERITY),
                speed,OptionalInt.empty());
    }

    private static Optional<ProficiencyRank> rank(ProficiencyState state, CharacterCatalog catalog,
                                                  DefinitionRef target, boolean originRecorded) {
        var rank = state.rank(catalog,target);
        return rank == ProficiencyRank.NONE && !originRecorded ? Optional.empty() : Optional.of(rank);
    }

    private static RollView roll(AbilityScores scores, Ability ability, int pb, ProficiencyRank rank,
                                 ModifierContext context, Set<ModifierTarget> targets, List<ModifierBundle> active) {
        var projection = CharacterStatistics.resolveD20(scores,ability,pb,rank,context,targets,active);
        return new RollView(CharacterStatistics.testModifier(scores,ability,pb,rank),projection.value(),
                projection.rollMode(),projection.extraDiceTerms());
    }

    private static <T extends CharacterDefinition> List<T> ordered(CharacterCatalog cat,List<T> definitions) {
        return definitions.stream().sorted(Comparator.comparing((T d) -> cat.displayName(d.ref()),String.CASE_INSENSITIVE_ORDER)
                .thenComparing(d -> d.ref().id())).toList();
    }
    private static ReferenceView view(CharacterCatalog cat,CharacterDefinition definition) {
        return new ReferenceView(definition.ref(),cat.displayName(definition.ref()));
    }
    private static List<ReferenceView> views(CharacterCatalog catalog, Set<DefinitionRef> refs) {
        return ordered(catalog,refs.stream().map(ref -> catalog.require(ref,CharacterDefinition.class)).toList())
                .stream().map(definition -> view(catalog,definition)).toList();
    }

    private record ResourceDescriptor(ResourceKind kind, Optional<ReferenceView> owner, Optional<String> metricKey,
                                      OptionalInt spellRank, OptionalInt hitDieSides) {
        static final ResourceDescriptor UNKNOWN = new ResourceDescriptor(ResourceKind.OTHER,Optional.empty(),
                Optional.empty(),OptionalInt.empty(),OptionalInt.empty());
        ResourceView view(ResourcePoolSnapshot pool) { return new ResourceView(pool,kind,owner,metricKey,spellRank,hitDieSides); }
    }
    private static void metricDescriptors(Map<DefinitionRef,ResourceDescriptor> descriptors, ReferenceView owner,
                                          ClassNumericProgression.Row row, ResourceKind kind) {
        for (String key : row.resourceKeys()) descriptors.put(CharacterCapacity.metricResourceRef(owner.ref(),key),
                new ResourceDescriptor(kind,Optional.of(owner),Optional.of(key),OptionalInt.empty(),OptionalInt.empty()));
    }
}
