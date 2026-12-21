package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.modifiers.*;
import dev.chronicles.engine.domain.dice.*;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.rules.*;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;
import static dev.chronicles.engine.domain.characters.CharacterSheet.*;
import static dev.chronicles.engine.domain.characters.modifiers.ModifierTarget.*;

public final class CharacterSheetChecks {
    private static CharacterState custom() { return CharacterCreationPipelineChecks.completedCustomCharacter(); }
    private static AbilityView ability(CharacterSheet sheet, Ability ability) {
        return sheet.abilities().stream().filter(a -> a.ability()==ability).findFirst().orElseThrow();
    }
    private static SkillView skill(CharacterSheet sheet, String name) {
        return sheet.skills().stream().filter(s -> s.skill().name().equals(name)).findFirst().orElseThrow();
    }
    private static ResourceView resource(CharacterSheet sheet, ResourceKind kind) {
        return sheet.resources().stream().filter(r -> r.kind()==kind).findFirst().orElseThrow();
    }
    private static ResourceView metric(CharacterSheet sheet,String key) {
        return sheet.resources().stream().filter(r -> r.metricKey().equals(Optional.of(key))).findFirst().orElseThrow();
    }
    private static CharacterState legacy(Campaign c,int level,long xp) {
        var player = new PlayerCharacter(UUID.randomUUID(),c.id(),"Legacy",
                new AbilityScores(14,12,14,14,10,8),new HitPoints(12,9,0),
                new CharacterProgression(level,xp),new Inventory(c.id(),List.of()));
        return CharacterState.restore(c,player,Optional.empty());
    }
    private static ModifierBundle modifiers(CharacterState state, Modifier... modifiers) {
        return new ModifierBundle(new ModifierSource(state.campaignId(),state.id(),UUID.randomUUID(),
                ModifierSource.Kind.ACTIVE_EFFECT,ref()),Optional.empty(),0,0,List.of(modifiers));
    }
    private static Modifier.Numeric add(String id,ModifierTarget target,int value) {
        return new Modifier.Numeric(id,target,ModifierCondition.ALWAYS,Modifier.Operation.ADD,value,0);
    }

    public static void originAndCatalogBackedSkillsReflectValidatedCharacter() {
        var state = custom();
        var sheet = CharacterSheetProjector.project(state);
        equal(Coverage.ORIGIN_RECORDED,sheet.coverage());
        equal("Элариан Морвейн",sheet.profile().displayName());
        equal(state.id(),sheet.id()); equal(state.campaignId(),sheet.campaignId());
        var origin = sheet.origin().orElseThrow();
        equal("Astral Knight",origin.startingClass().name());
        equal("Moonkin",origin.species().name()); equal(Size.MEDIUM,origin.size());
        equal("Navigator",origin.background().name()); equal("Grove",origin.lineage().orElseThrow().name());
        equal(new MovementView(40,40),sheet.walkingSpeed().orElseThrow());
        equal(6,sheet.abilities().size()); equal(19,sheet.skills().size());
        equal(18,ability(sheet,Ability.CONSTITUTION).baseScore());
        equal(4,ability(sheet,Ability.CONSTITUTION).baseModifier());
        equal(Optional.of(ProficiencyRank.PROFICIENT),ability(sheet,Ability.STRENGTH).savingThrowRank());
        equal(Optional.of(ProficiencyRank.NONE),ability(sheet,Ability.DEXTERITY).savingThrowRank());
        equal(Optional.of(ProficiencyRank.PROFICIENT),skill(sheet,"Astral Navigation").rank());
        equal(4,skill(sheet,"Astral Navigation").check().orElseThrow().baseFixedBonus());
        equal(Optional.of(ProficiencyRank.NONE),skill(sheet,"Perception").rank());
        equal(OptionalInt.of(10),sheet.basePassivePerception());
        equal(1,sheet.baseDexterityInitiativeBonus());
        equal(List.of("Common","Elvish","Moon Speech"),sheet.languages().stream().map(ReferenceView::name).toList());
        equal(3,origin.originLanguages().size());
        equal(1,sheet.acquiredFeatures().size());
        equal("Astral Constitution",sheet.acquiredFeatures().getFirst().feature().name());
        equal(2,sheet.acquiredFeatures().getFirst().selection().abilityIncreases().get(Ability.CONSTITUTION));
        equal(OptionalInt.empty(),sheet.armorClass());
        equal(state.runtimeSnapshot().character().inventory(),sheet.inventory());
    }

    public static void liveProjectionsDoNotRefillResourcesOrRetainMutableState() {
        var state = custom();
        var initial = state.runtimeSnapshot();
        var first = CharacterSheetProjector.project(state);
        equal(initial,state.runtimeSnapshot());
        var points = metric(first,"astral.points").balance();
        equal(2,points.capacity()); equal(1,points.available());
        equal(ResourceKind.CLASS_METRIC,metric(first,"astral.points").kind());
        equal(OptionalInt.of(10),resource(first,ResourceKind.HIT_DICE).hitDieSides());
        state.spendResource(points.ref(),1);
        state.applyResolvedDamage(4);
        state.awardExperience(300);
        state.updateProfile(CharacterProfile.fromDisplayName("New name"));
        var second = CharacterSheetProjector.project(state);
        equal(14,first.hitPoints().current()); equal(10,second.hitPoints().current());
        equal(1,metric(first,"astral.points").balance().available());
        equal(0,metric(second,"astral.points").balance().available());
        equal(0L,first.progression().experience()); equal(300L,second.progression().experience());
        equal(OptionalLong.of(0),second.progression().experienceUntilNextLevel());
        equal(true,second.progression().eligibleForNextLevel());
        equal("New name",second.summary().displayName());
        state.advanceNumeric(1,first.classes().getFirst().characterClass().ref());
        var third = CharacterSheetProjector.project(state);
        equal(2,third.progression().level()); equal(2,third.classes().getFirst().level());
        equal(3,metric(third,"astral.points").balance().capacity());
        equal(first.origin(),third.origin());
        equal(OptionalLong.of(900),third.progression().nextLevelThreshold());
    }

    public static void legacyUnallocatedDataDoesNotInventOriginsOrTraining() {
        var state = legacy(campaign(RuleMode.STRICT_DND),1,10);
        state.addResource(new ResourcePoolSnapshot(ref(),5,2));
        var before = state.runtimeSnapshot();
        var sheet = CharacterSheetProjector.project(state);
        equal(Coverage.LEGACY_UNALLOCATED,sheet.coverage()); equal(Optional.empty(),sheet.origin());
        equal(List.of(),sheet.classes()); equal(List.of(),sheet.skills());
        equal(Optional.empty(),sheet.spellCapacity()); equal(OptionalInt.empty(),sheet.basePassivePerception());
        equal(Optional.empty(),ability(sheet,Ability.STRENGTH).savingThrowRank());
        equal(Optional.empty(),ability(sheet,Ability.STRENGTH).savingThrow());
        equal(Optional.empty(),sheet.walkingSpeed()); equal(OptionalInt.empty(),sheet.armorClass());
        equal(2,resource(sheet,ResourceKind.OTHER).balance().available());
        equal(OptionalLong.of(290),sheet.progression().experienceUntilNextLevel());
        equal(before,state.runtimeSnapshot());
    }

    public static void multiclassCapacityAndActualBalancesRemainSeparate() {
        var c = campaign(RuleMode.STRICT_DND);
        var catalog = baseline(c);
        var wizard = named(catalog,ClassDefinition.class,"Wizard");
        var warlock = named(catalog,ClassDefinition.class,"Warlock");
        var levels = new ClassLevels(List.of(new ClassLevels.Entry(wizard.ref(),1,Optional.empty()),
                new ClassLevels.Entry(warlock.ref(),1,Optional.empty())));
        var abilities = new AbilityScores(14,14,14,14,14,14);
        var player = new PlayerCharacter(UUID.randomUUID(),c.id(),"Legacy caster",abilities,
                new HitPoints(16,14,0),new CharacterProgression(2,300),new Inventory(c.id(),List.of()));
        var resources = CharacterCapacity.managedResources(c,catalog,levels,abilities).entrySet().stream()
                .map(e -> new ResourcePoolSnapshot(e.getKey(),e.getValue(),Math.max(0,e.getValue()-1))).toList();
        var state = CharacterState.restore(c,new CharacterRuntimeSnapshot(player,resources,Optional.of(levels)),
                Optional.empty(),catalog);
        var sheet = CharacterSheetProjector.project(state);
        equal(Coverage.LEGACY_PARTIAL,sheet.coverage());
        equal(List.of("Wizard","Warlock"),sheet.classes().stream().map(cl -> cl.characterClass().name()).toList());
        equal(2,sheet.spellCapacity().orElseThrow().ordinary().count(1));
        equal(1,sheet.spellCapacity().orElseThrow().pact().get(warlock.ref()).count());
        var normal = resource(sheet,ResourceKind.ORDINARY_SLOT);
        var pact = resource(sheet,ResourceKind.PACT_SLOT);
        equal(2,normal.balance().capacity()); equal(1,normal.balance().available());
        equal(1,pact.balance().capacity()); equal(0,pact.balance().available());
        equal(OptionalInt.of(1),pact.spellRank()); equal(warlock.ref(),pact.owner().orElseThrow().ref());
        equal(Optional.empty(),skill(sheet,"Perception").rank());
        equal(Optional.empty(),skill(sheet,"Perception").check());
        equal(OptionalInt.empty(),sheet.basePassivePerception());
        equal(18,sheet.skills().size());
    }

    public static void contextualModifiersProjectWithoutRollingOrMutating() {
        var state = custom();
        var before = state.runtimeSnapshot();
        var base = CharacterSheetProjector.project(state);
        var navigation = skill(base,"Astral Navigation").skill().ref();
        var bundle = modifiers(state,
                add("int",ModifierTarget.ability(Ability.INTELLIGENCE),2),
                new Modifier.Numeric("moon",ModifierTarget.skill(navigation),
                        new ModifierCondition(Set.of("moonlight"),Set.of()),Modifier.Operation.ADD,2,0),
                add("int-check",ModifierTarget.abilityCheck(Ability.INTELLIGENCE),1),
                new Modifier.RollTrait("adv",ABILITY_CHECK,ModifierCondition.ALWAYS,Modifier.Trait.ADVANTAGE),
                new Modifier.ExtraDice("die",ModifierTarget.skill(navigation),ModifierCondition.ALWAYS,new DiceTerm(1,4)),
                add("str-save",ModifierTarget.savingThrow(Ability.STRENGTH),3),
                add("speed",WALK_SPEED,5),add("ac",ARMOR_CLASS,2));
        var projected = CharacterSheetProjector.project(state,Set.of("moonlight"),List.of(bundle));
        var check = skill(projected,"Astral Navigation").check().orElseThrow();
        equal(4,check.baseFixedBonus()); equal(8,check.contextualFixedBonus());
        equal(RollMode.ADVANTAGE,check.mode()); equal(1,check.extraDice().size());
        equal(4,check.extraDice().getFirst().sides());
        equal(14,ability(projected,Ability.INTELLIGENCE).baseScore());
        equal(16,ability(projected,Ability.INTELLIGENCE).effectiveScore());
        var strength = ability(projected,Ability.STRENGTH).savingThrow().orElseThrow();
        equal(strength.baseFixedBonus()+3,strength.contextualFixedBonus());
        equal(RollMode.NORMAL,strength.mode());
        equal(new MovementView(40,45),projected.walkingSpeed().orElseThrow());
        equal(base.basePassivePerception(),projected.basePassivePerception());
        equal(OptionalInt.empty(),projected.armorClass());
        equal(6,skill(CharacterSheetProjector.project(state,Set.of(),List.of(bundle)),
                "Astral Navigation").check().orElseThrow().contextualFixedBonus());
        equal(before,state.runtimeSnapshot());
        reject(() -> CharacterSheetProjector.project(custom(),Set.of("moonlight"),List.of(bundle)));
        reject(() -> CharacterSheetProjector.project(state,Set.of(),List.of(modifiers(state,add("speed",WALK_SPEED,-50)))));
    }

    public static void customThresholdsAndCampaignCapUsePinnedRuleSet() {
        var c = new Campaign(UUID.randomUUID(),"Custom",new CampaignSettings(
                new RuleSetRef("custom","1",RuleMode.CUSTOM_DND),2,Optional.of(ref())),GameMode.EXPLORATION);
        var progression = new CustomProgression(c.settings().customProgression().orElseThrow(),
                List.of(new ProgressionStep(1,0,3),new ProgressionStep(2,777,4)));
        var player = new PlayerCharacter(UUID.randomUUID(),c.id(),"Custom",new AbilityScores(10,10,10,10,10,10),
                new HitPoints(8,8,0),new CharacterProgression(1,400),new Inventory(c.id(),List.of()));
        var state = CharacterState.restore(c,player,Optional.of(progression));
        var progress = CharacterSheetProjector.project(state).progression();
        equal(3,progress.proficiencyBonus()); equal(OptionalLong.of(777),progress.nextLevelThreshold());
        equal(OptionalLong.of(377),progress.experienceUntilNextLevel());
        var cap = legacy(campaign(RuleMode.STRICT_DND),20,355000);
        var max = CharacterSheetProjector.project(cap).progression();
        equal(20,max.maximumLevel()); equal(OptionalLong.empty(),max.nextLevelThreshold());
        equal(OptionalLong.empty(),max.experienceUntilNextLevel()); equal(false,max.eligibleForNextLevel());
    }

    public static void immutableViewsAndReducedSummaryDoNotExposeNarrativeFields() {
        var state = custom();
        state.updateProfile(new CharacterProfile("Name",Optional.of("Surname"),OptionalInt.of(35),Optional.empty(),
                Optional.of("PRIVATE BACKSTORY"),Optional.empty(),Optional.empty(),Optional.empty(),Optional.empty(),
                Optional.of(UUID.randomUUID()),Map.of("Secret","PRIVATE DETAILS")));
        var sheet = CharacterSheetProjector.project(state);
        var summary = sheet.summary();
        equal("Name Surname",summary.displayName());
        equal(sheet.profile().portraitMediaId(),summary.portraitMediaId());
        equal(false,summary.toString().contains("PRIVATE"));
        equal("Moonkin",summary.species().orElseThrow().name());
        immutable(() -> sheet.skills().clear());
        immutable(() -> sheet.classes().getFirst().classMetrics().clear());
        immutable(() -> sheet.resources().clear());
        immutable(() -> summary.classes().clear());
        immutable(() -> sheet.origin().orElseThrow().originLanguages().clear());
    }

    private static void immutable(Runnable action) {
        try { action.run(); } catch (UnsupportedOperationException expected) { return; }
        throw new AssertionError("Expected immutable collection");
    }
}
