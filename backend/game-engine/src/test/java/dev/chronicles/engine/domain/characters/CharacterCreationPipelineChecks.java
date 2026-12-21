package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.CharacterCreation.*;
import dev.chronicles.engine.domain.characters.CharacterCreationPipeline.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.*;
import dev.chronicles.engine.domain.characters.TrainingProfile.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.dice.*;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;
import static dev.chronicles.engine.domain.characters.CharacterCreationChecks.id;

public final class CharacterCreationPipelineChecks {
    private record Fixture(Campaign campaign, CharacterCatalog catalog, Draft draft, CharacterProfile profile,
                           ClassDefinition cls, BackgroundDefinition background, SpeciesDefinition species,
                           FeatureDefinition feature, DefinitionRef choice, DefinitionRef chosenSkill,
                           List<CharacterDefinition> definitions) {
        Map<Milestone, Selection> features() {
            return Map.of(new Milestone(cls.ref(), 1, feature.ref()), new Selection(Map.of(), Map.of(Ability.CONSTITUTION, 2)));
        }
        Map<DefinitionRef, List<DefinitionRef>> training() { return Map.of(choice, List.of(chosenSkill)); }
        Request request() { return new Request(draft, profile, training(), features()); }
    }

    private static Fixture fixture(boolean loadouts) {
        var c = campaign(RuleMode.CUSTOM_DND);
        var baseline = baseline(c);
        var athletics = id(baseline, SkillDefinition.class, "Athletics");
        var history = id(baseline, SkillDefinition.class, "History");
        var skill = new SkillDefinition(ref(), "Astral Navigation", Ability.INTELLIGENCE);
        var language = new LanguageDefinition(ref(), "Moon Speech", true);
        var feature = new FeatureDefinition(ref(), "Astral Constitution", FeatureKind.CLASS_FEATURE,
                FeatureSelection.UNSPECIFIED, Optional.of(FeatureGrantRule.abilityIncrease(
                        new FeatureGrantRule.AbilityIncrease(1,24,List.of(List.of(2))))));
        var rows = List.of(
                new ClassNumericProgression.Row(1, Map.of("astral.points",2), Map.of("astral.focus",Ability.CONSTITUTION),
                        Optional.empty(),Set.of("astral.points","astral.focus"),true),
                new ClassNumericProgression.Row(2, Map.of("astral.points",3), Map.of("astral.focus",Ability.CONSTITUTION),
                        Optional.empty(),Set.of("astral.points","astral.focus"),true));
        var cls = new ClassDefinition(ref(), "Astral Knight", 10, 2, 0, List.of(Map.of()),
                Set.of(Ability.STRENGTH), 1, Set.of(athletics), Map.of(1,Set.of(feature.ref())),
                Optional.of(new ClassNumericProgression(1,rows)));
        var species = new SpeciesDefinition(ref(), "Moonkin", Set.of(Size.MEDIUM), 35, Set.of());
        var lineage = new LineageDefinition(ref(), "Grove", species.ref(), OptionalInt.of(40), Set.of());
        var bg = new BackgroundDefinition(ref(), "Navigator", Set.of(Ability.CONSTITUTION,Ability.INTELLIGENCE),
                List.of(List.of(2,1)), 20, Set.of(history), Set.of());
        var choice = new Choice(ref(), ProficiencyRank.PROFICIENT, 1, Options.EXPLICIT, Set.of(skill.ref()));
        var startingTraining = new TrainingProfile(ref(), "Class training", cls.ref(), Phase.CLASS_START,
                Map.of(), List.of(choice));
        var backgroundTraining = new TrainingProfile(ref(), "Background training", bg.ref(), Phase.BACKGROUND,
                Map.of(), List.of());
        List<CharacterDefinition> definitions = new ArrayList<>(List.of(skill,language,feature,cls,species,lineage,bg,
                startingTraining,backgroundTraining,new StartingResourcePolicy(ref(),"Astral initial resources",cls.ref(),
                        Map.of("astral.points",StartingResourcePolicy.InitialBalance.fixed(1),
                                "astral.focus",StartingResourcePolicy.InitialBalance.full()))));
        if (loadouts) {
            definitions.add(new EmptyStartingEquipment(ref(), "No starting class equipment", cls.ref()));
            definitions.add(new EmptyStartingEquipment(ref(), "No starting background equipment", bg.ref()));
        }
        var catalog = CharacterCatalog.resolve(c, Optional.of(new ApprovedCharacterContent(c.id(),c.settings().rules(),definitions)));
        var d = new Draft(cls.ref(),Optional.empty(),species.ref(),Size.MEDIUM,bg.ref(),AbilityMethod.STANDARD_ARRAY,
                new AbilityScores(15,12,14,13,10,8),Map.of(Ability.CONSTITUTION,2,Ability.INTELLIGENCE,1),
                List.of(athletics),List.of(language.ref(),id(baseline,LanguageDefinition.class,"Elvish")),
                Optional.of(lineage.ref()),Optional.empty());
        return new Fixture(c,catalog,d,CharacterProfile.fromDisplayName("Элариан Морвейн"),cls,bg,species,
                feature,choice.ref(),skill.ref(),List.copyOf(definitions));
    }
    private static CharacterState create(Fixture f, Request request) {
        return CharacterCreationPipeline.create(f.campaign(),f.catalog(),UUID.randomUUID(),request,List.of(),Optional.empty());
    }

    static CharacterState completedCustomCharacter() {
        var f = fixture(true);
        return create(f,f.request());
    }

    public static void completeApprovedCustomCreationInitializesOnlyValidatedValues() {
        var f = fixture(true);
        var preview = CharacterCreationPipeline.preview(f.campaign(),f.catalog(),f.draft(),List.of(),Optional.empty());
        equal(true,preview.supported());
        equal(13,preview.proficiency().base().baseStartingHp());
        equal(40,preview.origin().baseSpeedFeet(f.catalog()));
        UUID assigned = UUID.randomUUID();
        var state = CharacterCreationPipeline.create(f.campaign(),f.catalog(),assigned,f.request(),List.of(),Optional.empty());
        var saved = state.runtimeSnapshot();
        equal(assigned,state.id()); equal(f.campaign().id(),state.campaignId());
        equal(1,state.level()); equal(0L,state.experiencePoints()); equal(2,state.proficiencyBonus());
        equal(18,saved.character().abilities().constitution());
        equal(14,state.maximumHp()); equal(14,state.currentHp()); equal(0,state.temporaryHp());
        equal(4,state.resourceAvailable(CharacterCapacity.metricResourceRef(f.cls().ref(),"astral.focus")));
        equal(1,state.resourceAvailable(CharacterCapacity.metricResourceRef(f.cls().ref(),"astral.points")));
        equal(1,state.resourceAvailable(CharacterCapacity.hitDiceResourceRef(f.cls().ref())));
        equal(f.profile(),state.profile()); equal(preview.origin(),state.origin().orElseThrow());
        equal(Set.of(f.feature().ref()),state.acquiredFeatureRefs());
        equal(ProficiencyRank.PROFICIENT,state.proficiencies().rank(f.catalog(),f.chosenSkill()));
        equal(true,state.proficiencies().savingThrow(f.catalog(),Ability.STRENGTH));
        equal(true,state.proficiencies().knowsLanguage(f.catalog(),f.draft().additionalLanguages().getFirst()));
        equal(true,saved.character().inventory().items().isEmpty());
        equal(saved,CharacterState.restore(f.campaign(),saved,Optional.empty(),f.catalog()).runtimeSnapshot());
    }

    public static void originSurvivesLevelUpAndProfileUpdates() {
        var f = fixture(true);
        var state = create(f,f.request());
        var origin = state.origin().orElseThrow();
        state.awardExperience(300);
        state.advanceNumeric(1,f.cls().ref());
        equal(2,state.level()); equal(origin,state.origin().orElseThrow());
        state.updateProfile(CharacterProfile.fromDisplayName("New name"));
        equal(origin,state.origin().orElseThrow());
        var saved = state.runtimeSnapshot();
        equal(saved,CharacterState.restore(f.campaign(),saved,Optional.empty(),f.catalog()).runtimeSnapshot());
    }

    public static void standardOriginsHaveMandatoryBlockersInBothRulesModes() {
        for (var mode : RuleMode.values()) {
            var c = campaign(mode);
            var cat = baseline(c);
            var draft = CharacterCreationChecks.criminal(cat,CharacterCreationChecks.increases(),
                    CharacterCreationChecks.classSkills(cat),CharacterCreationChecks.languages(cat));
            var preview = CharacterCreationPipeline.preview(c,cat,draft,List.of(),Optional.empty());
            equal(false,preview.supported());
            equal(2L,preview.blockers().stream().filter(b -> b.code()==BlockerCode.STARTING_EQUIPMENT).count());
            equal(true,preview.blockers().stream().anyMatch(b -> b.code()==BlockerCode.ORIGIN_FEAT));
            equal(true,preview.blockers().stream().anyMatch(b -> b.code()==BlockerCode.ORIGIN_FEATURE));
            reject(() -> CharacterCreationPipeline.create(c,cat,UUID.randomUUID(),
                    new Request(draft,CharacterProfile.fromDisplayName("Official"),Map.of(),Map.of()),List.of(),Optional.empty()));
        }
    }

    public static void emptyLoadoutMustBeExplicitCustomCatalogContent() {
        var f = fixture(false);
        var preview = CharacterCreationPipeline.preview(f.campaign(),f.catalog(),f.draft(),List.of(),Optional.empty());
        equal(2L,preview.blockers().stream().filter(b -> b.code()==BlockerCode.STARTING_EQUIPMENT).count());
        reject(() -> create(f,f.request()));
        var official = id(f.catalog(),ClassDefinition.class,"Fighter");
        List<CharacterDefinition> forged = new ArrayList<>(f.definitions());
        forged.add(new EmptyStartingEquipment(ref(),"Override official",official));
        reject(() -> CharacterCatalog.resolve(f.campaign(),Optional.of(new ApprovedCharacterContent(
                f.campaign().id(),f.campaign().settings().rules(),forged))));
        var duplicate = new ArrayList<>(f.definitions());
        duplicate.add(new EmptyStartingEquipment(ref(),"Empty",f.cls().ref()));
        duplicate.add(new EmptyStartingEquipment(ref(),"Duplicate",f.cls().ref()));
        reject(() -> CharacterCatalog.resolve(f.campaign(),Optional.of(new ApprovedCharacterContent(
                f.campaign().id(),f.campaign().settings().rules(),duplicate))));
        var invalid = new ArrayList<>(f.definitions());
        invalid.add(new EmptyStartingEquipment(ref(),"Incorrect owner",f.species().ref()));
        reject(() -> CharacterCatalog.resolve(f.campaign(),Optional.of(new ApprovedCharacterContent(
                f.campaign().id(),f.campaign().settings().rules(),invalid))));
    }

    public static void mandatorySelectionsCannotBeOmittedOrForged() {
        var f = fixture(true);
        reject(() -> create(f,new Request(f.draft(),f.profile(),Map.of(),f.features())));
        reject(() -> create(f,new Request(f.draft(),f.profile(),f.training(),Map.of())));
        reject(() -> create(f,new Request(f.draft(),f.profile(),Map.of(f.choice(),
                List.of(id(f.catalog(),SkillDefinition.class,"Stealth"))),f.features())));
        var bad = Map.of(new Milestone(f.cls().ref(),1,f.feature().ref()),new Selection(Map.of(),Map.of(Ability.CONSTITUTION,3)));
        reject(() -> create(f,new Request(f.draft(),f.profile(),f.training(),bad)));
        reject(() -> CharacterCreationPipeline.create(campaign(RuleMode.CUSTOM_DND),f.catalog(),UUID.randomUUID(),
                f.request(),List.of(),Optional.empty()));
        equal(1,create(f,f.request()).level());
    }

    private static Draft scores(Draft draft, AbilityMethod method, AbilityScores scores) {
        return new Draft(draft.characterClass(),draft.subclass(),draft.species(),draft.size(),draft.background(),
                method,scores,draft.abilityIncreases(),draft.classSkills(),draft.additionalLanguages(),
                draft.lineage(),draft.lineageSpellcastingAbility());
    }

    public static void finalizationRevalidatesPointBuyAndTrustedRolls() {
        var f = fixture(true);
        var pointBuy = scores(f.draft(),AbilityMethod.POINT_BUY,new AbilityScores(15,8,15,15,8,8));
        equal(19,create(f,new Request(pointBuy,f.profile(),f.training(),f.features())).snapshot().abilities().constitution());
        var overspent = scores(f.draft(),AbilityMethod.POINT_BUY,new AbilityScores(15,15,15,15,15,15));
        reject(() -> create(f,new Request(overspent,f.profile(),f.training(),f.features())));
        int[] faces = {6,6,6,1,5,5,5,1,4,4,4,1,3,3,3,1,2,2,2,1,1,1,1,1};
        int[] cursor = {0};
        var rolls = AbilityGeneration.rollScores(new DiceService(sides -> faces[cursor[0]++]));
        var rolled = scores(f.draft(),AbilityMethod.ROLLED,new AbilityScores(15,12,18,9,6,3));
        var request = new Request(rolled,f.profile(),f.training(),f.features());
        reject(() -> create(f,request));
        var state = CharacterCreationPipeline.create(f.campaign(),f.catalog(),UUID.randomUUID(),
                request,rolls,Optional.empty());
        equal(22,state.snapshot().abilities().constitution());
        var wrong = scores(f.draft(),AbilityMethod.ROLLED,new AbilityScores(15,12,17,9,6,3));
        reject(() -> CharacterCreationPipeline.create(f.campaign(),f.catalog(),UUID.randomUUID(),
                new Request(wrong,f.profile(),f.training(),f.features()),rolls,Optional.empty()));
    }

    public static void savedOriginChecksStartingAllocationAndGrants() {
        var f = fixture(true);
        var saved = create(f,f.request()).runtimeSnapshot();
        var origin = saved.origin().orElseThrow();
        var withoutLanguage = new ProficiencyState(saved.proficiencies().grants().stream()
                .filter(g -> g.source().phase()!=Phase.ORIGIN_LANGUAGE).toList());
        reject(() -> CharacterState.restore(f.campaign(),new CharacterRuntimeSnapshot(saved.character(),saved.resources(),
                saved.classLevels(),saved.featureAcquisitions(),withoutLanguage,saved.profile(),saved.origin()),Optional.empty(),f.catalog()));
        reject(() -> CharacterState.restore(f.campaign(),new CharacterRuntimeSnapshot(saved.character(),saved.resources(),
                saved.classLevels(),List.of(),saved.proficiencies(),saved.profile(),saved.origin()),Optional.empty(),f.catalog()));
        var forged = new CharacterOrigin(origin.startingClass(),origin.startingSubclass(),origin.species(),Size.LARGE,
                origin.background(),origin.lineage(),origin.lineageSpellcastingAbility(),origin.initialClassSkills(),origin.additionalLanguages());
        reject(() -> CharacterState.restore(f.campaign(),new CharacterRuntimeSnapshot(saved.character(),saved.resources(),
                saved.classLevels(),saved.featureAcquisitions(),saved.proficiencies(),saved.profile(),Optional.of(forged)),
                Optional.empty(),f.catalog()));
        var legacy = new CharacterRuntimeSnapshot(saved.character(),saved.resources(),saved.classLevels(),
                saved.featureAcquisitions(),saved.proficiencies(),saved.profile());
        equal(Optional.empty(),CharacterState.restore(f.campaign(),legacy,Optional.empty(),f.catalog()).origin());
    }

    public static void customResourceBalancesMustBeExplicitAndWithinCapacity() {
        var f = fixture(true);
        var without = f.definitions().stream().filter(d -> !(d instanceof StartingResourcePolicy)).toList();
        var cat = CharacterCatalog.resolve(f.campaign(),Optional.of(new ApprovedCharacterContent(
                f.campaign().id(),f.campaign().settings().rules(),without)));
        var preview = CharacterCreationPipeline.preview(f.campaign(),cat,f.draft(),List.of(),Optional.empty());
        equal(true,preview.blockers().stream().anyMatch(b -> b.code()==BlockerCode.STARTING_RESOURCE));
        reject(() -> CharacterCreationPipeline.create(f.campaign(),cat,UUID.randomUUID(),f.request(),List.of(),Optional.empty()));
        var invalid = new ArrayList<>(without);
        invalid.add(new StartingResourcePolicy(ref(),"Incomplete",f.cls().ref(),
                Map.of("astral.focus",StartingResourcePolicy.InitialBalance.full())));
        reject(() -> CharacterCatalog.resolve(f.campaign(),Optional.of(new ApprovedCharacterContent(
                f.campaign().id(),f.campaign().settings().rules(),invalid))));
        var tooHigh = new ArrayList<>(without);
        tooHigh.add(new StartingResourcePolicy(ref(),"Too much",f.cls().ref(),
                Map.of("astral.focus",StartingResourcePolicy.InitialBalance.full(),
                        "astral.points",StartingResourcePolicy.InitialBalance.fixed(3))));
        var excessive = CharacterCatalog.resolve(f.campaign(),Optional.of(new ApprovedCharacterContent(
                f.campaign().id(),f.campaign().settings().rules(),tooHigh)));
        reject(() -> CharacterCreationPipeline.create(f.campaign(),excessive,UUID.randomUUID(),f.request(),List.of(),Optional.empty()));
        reject(() -> StartingResourcePolicy.InitialBalance.fixed(-1));
    }

    public static void approvedLevelOneSubclassGrantsArePersisted() {
        var f = fixture(true);
        var subFeature = new FeatureDefinition(ref(),"Starlight access",FeatureKind.SUBCLASS_FEATURE,
                FeatureSelection.UNSPECIFIED,Optional.of(FeatureGrantRule.unlock()));
        var cls = new ClassDefinition(f.cls().ref(),f.cls().name(),f.cls().hitDieSides(),
                f.cls().maximumClassLevel(),1,f.cls().multiclassAbilityAlternatives(),f.cls().savingThrows(),
                f.cls().skillChoiceCount(),f.cls().skillOptions(),f.cls().declaredFeaturesByLevel(),f.cls().numericProgression());
        var sub = new SubclassDefinition(ref(),"Star Guardian",cls.ref(),Map.of(1,Set.of(subFeature.ref())));
        List<CharacterDefinition> data = new ArrayList<>(f.definitions().stream().filter(d -> !d.ref().equals(cls.ref())).toList());
        data.add(cls); data.add(sub); data.add(subFeature);
        var cat = CharacterCatalog.resolve(f.campaign(),Optional.of(new ApprovedCharacterContent(
                f.campaign().id(),f.campaign().settings().rules(),data)));
        reject(() -> CharacterCreationPipeline.preview(f.campaign(),cat,f.draft(),List.of(),Optional.empty()));
        var d = f.draft();
        var selected = new Draft(d.characterClass(),Optional.of(sub.ref()),d.species(),d.size(),d.background(),
                d.abilityMethod(),d.baseAbilities(),d.abilityIncreases(),d.classSkills(),d.additionalLanguages(),
                d.lineage(),d.lineageSpellcastingAbility());
        var state = CharacterCreationPipeline.create(f.campaign(),cat,UUID.randomUUID(),
                new Request(selected,f.profile(),f.training(),f.features()),List.of(),Optional.empty());
        equal(Optional.of(sub.ref()),state.origin().orElseThrow().startingSubclass());
        equal(Optional.of(sub.ref()),state.classLevels().orElseThrow().entries().getFirst().subclass());
        equal(Set.of(f.feature().ref(),subFeature.ref()),state.acquiredFeatureRefs());
        var saved = state.runtimeSnapshot();
        equal(saved,CharacterState.restore(f.campaign(),saved,Optional.empty(),cat).runtimeSnapshot());
    }

    public static void unresolvedCustomOriginFeatureAndSpellChoicesBlockCreation() {
        var f = fixture(true);
        var trait = new FeatureDefinition(ref(),"Moon glow",FeatureKind.SPECIES_TRAIT);
        var species = new SpeciesDefinition(f.species().ref(),f.species().name(),f.species().sizes(),
                f.species().baseSpeedFeet(),Set.of(trait.ref()));
        var rows = f.cls().numericProgression().orElseThrow().rows();
        var first = rows.getFirst();
        var casting = ClassNumericProgression.Casting.ordinary(Ability.INTELLIGENCE,2,1,1,
                new ClassNumericProgression.SpellSlots(Map.of(1,2)));
        var castRow = new ClassNumericProgression.Row(1,first.fixedValues(),first.modifierUses(),
                Optional.of(casting),first.resourceKeys(),true);
        var cls = new ClassDefinition(f.cls().ref(),f.cls().name(),f.cls().hitDieSides(),
                f.cls().maximumClassLevel(),f.cls().subclassLevel(),f.cls().multiclassAbilityAlternatives(),
                f.cls().savingThrows(),f.cls().skillChoiceCount(),f.cls().skillOptions(),f.cls().declaredFeaturesByLevel(),
                Optional.of(new ClassNumericProgression(1,List.of(castRow,rows.get(1)))));
        List<CharacterDefinition> data = new ArrayList<>(f.definitions().stream()
                .filter(d -> !d.ref().equals(cls.ref()) && !d.ref().equals(species.ref())).toList());
        data.add(trait); data.add(species); data.add(cls);
        var cat = CharacterCatalog.resolve(f.campaign(),Optional.of(new ApprovedCharacterContent(f.campaign().id(),
                f.campaign().settings().rules(),data)));
        var preview = CharacterCreationPipeline.preview(f.campaign(),cat,f.draft(),List.of(),Optional.empty());
        equal(true,preview.blockers().stream().anyMatch(b -> b.code()==BlockerCode.ORIGIN_FEATURE));
        equal(true,preview.blockers().stream().anyMatch(b -> b.code()==BlockerCode.SPELL_SELECTION));
        reject(() -> CharacterCreationPipeline.create(f.campaign(),cat,UUID.randomUUID(),f.request(),List.of(),Optional.empty()));
    }
}
