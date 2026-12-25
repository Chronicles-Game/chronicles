package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.ClassNumericProgression.Row;
import dev.chronicles.engine.domain.characters.FeatureAcquisition.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;

public final class CharacterGrantChecks {
    private static final AbilityScores SCORES = new AbilityScores(14,14,14,14,14,14);
    private static CharacterState state(Campaign c,CharacterCatalog cat,ClassLevels allocation,
                                        AbilityScores scores,long xp,int max,int hp) {
        var p = new PlayerCharacter(UUID.randomUUID(),c.id(),"Tester",scores,new HitPoints(max,hp,2),
                new CharacterProgression(allocation.totalLevel(),xp),new Inventory(c.id(),List.of()));
        var pools = CharacterCapacity.managedResources(c,cat,allocation,scores).entrySet().stream()
                .map(e -> new ResourcePoolSnapshot(e.getKey(),e.getValue(),e.getValue())).toList();
        return CharacterState.restore(c,new CharacterRuntimeSnapshot(p,pools,Optional.of(allocation)),Optional.empty(),cat);
    }
    private static ClassLevels allocation(ClassDefinition cls,int level,DefinitionRef sub) {
        return new ClassLevels(List.of(new ClassLevels.Entry(cls.ref(),level,Optional.ofNullable(sub))));
    }
    private static DefinitionRef namedFeature(CharacterCatalog cat,Map<Integer,Set<DefinitionRef>> schedule,int level,String name) {
        return schedule.get(level).stream().filter(ref -> cat.require(ref,FeatureDefinition.class).name().equals(name)).findFirst().orElseThrow();
    }
    private static ClassDefinition customClass(FeatureDefinition feature) {
        return new ClassDefinition(ref(),"Custom class",8,3,0,List.of(Map.of()),Set.of(),0,Set.of(),
                Map.of(2,Set.of(feature.ref()),3,Set.of(feature.ref())),Optional.of(new ClassNumericProgression(1,List.of(
                        new Row(1,Map.of(),Map.of(),Optional.empty(),Set.of(),false),
                        new Row(2,Map.of(),Map.of(),Optional.empty(),Set.of(),true),
                        new Row(3,Map.of(),Map.of(),Optional.empty(),Set.of(),true)))));
    }
    public static void fighterAdvancesAndAcquiresVerifiedUnlocks() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog cat = baseline(c);
        ClassDefinition fighter = named(cat,ClassDefinition.class,"Fighter");
        var state = state(c,cat,allocation(fighter,1,null),SCORES,900,12,6);
        var before = state.runtimeSnapshot();
        var preview = state.previewAdvancement(fighter.ref(),Optional.empty());
        equal(true,preview.blockers().isEmpty()); equal(2,preview.grants().size());
        equal(before,state.runtimeSnapshot());
        state.spendResource(CharacterCapacity.metricResourceRef(fighter.ref(),"secondWind.uses"),1);
        state.advance(1,fighter.ref(),Optional.empty(),Map.of());
        equal(2,state.level()); equal(20,state.maximumHp()); equal(10,state.currentHp());
        equal(1,state.resourceAvailable(CharacterCapacity.metricResourceRef(fighter.ref(),"secondWind.uses")));
        equal(1,state.resourceAvailable(CharacterCapacity.metricResourceRef(fighter.ref(),"actionSurge.uses")));
        equal(fighter.declaredFeaturesByLevel().get(2),state.acquiredFeatureRefs());
        var saved = state.runtimeSnapshot();
        reject(() -> state.advance(1,fighter.ref(),Optional.empty(),Map.of()));
        equal(saved,state.runtimeSnapshot());
        equal(saved,CharacterState.restore(c,saved,Optional.empty(),cat).runtimeSnapshot());
    }
    public static void subclassSelectionGrantsOnlySelectedSubclassFeatures() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog cat = CharacterCatalog.resolve(c,CharacterCatalog.OfficialProfile.PHB_2024,Optional.empty());
        ClassDefinition fighter = named(cat,ClassDefinition.class,"Fighter");
        SubclassDefinition champion = named(cat,SubclassDefinition.class,"Champion");
        SubclassDefinition battleMaster = named(cat,SubclassDefinition.class,"Battle Master");
        var state = state(c,cat,allocation(fighter,2,null),SCORES,900,20,10);
        var before = state.runtimeSnapshot();
        reject(() -> state.advance(2,fighter.ref(),Optional.empty(),Map.of()));
        reject(() -> state.advance(2,fighter.ref(),Optional.of(battleMaster.ref()),Map.of()));
        equal(before,state.runtimeSnapshot());
        state.advance(2,fighter.ref(),Optional.of(champion.ref()),Map.of());
        equal(3,state.level()); equal(champion.ref(),state.classLevels().orElseThrow().entries().getFirst().subclass().orElseThrow());
        equal(champion.declaredFeaturesByLevel().get(3),state.acquiredFeatureRefs());
    }
    public static void abilityIncreaseRecalculatesConstitutionHpForEveryLevel() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog cat = baseline(c);
        ClassDefinition monk = named(cat,ClassDefinition.class,"Monk");
        SubclassDefinition sub = named(cat,SubclassDefinition.class,"Warrior of the Open Hand");
        var state = state(c,cat,allocation(monk,3,sub.ref()),SCORES,2700,24,12);
        DefinitionRef asi = namedFeature(cat,monk.declaredFeaturesByLevel(),4,"Ability Score Improvement");
        var milestone = new Milestone(monk.ref(),4,asi);
        var before = state.runtimeSnapshot();
        reject(() -> state.advance(3,monk.ref(),Optional.empty(),Map.of()));
        reject(() -> state.advance(3,monk.ref(),Optional.empty(),Map.of(milestone,new Selection(Map.of(),Map.of(Ability.CONSTITUTION,3)))));
        equal(before,state.runtimeSnapshot());
        state.advance(3,monk.ref(),Optional.empty(),Map.of(milestone,new Selection(Map.of(),Map.of(Ability.CONSTITUTION,2))));
        equal(4,state.level()); equal(16,state.snapshot().abilities().constitution());
        equal(35,state.maximumHp()); equal(18,state.currentHp()); equal(2,state.temporaryHp());
        equal(true,state.acquiredFeatureRefs().contains(asi));
        equal(2,state.runtimeSnapshot().featureAcquisitions().size());
    }
    public static void recurringAbilityIncreaseHasDistinctMilestonesAndEnforcesCap() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog cat = baseline(c);
        ClassDefinition fighter = named(cat,ClassDefinition.class,"Fighter");
        SubclassDefinition sub = named(cat,SubclassDefinition.class,"Champion");
        var legacy = state(c,cat,allocation(fighter,5,sub.ref()),new AbilityScores(19,14,14,14,14,14),14000,44,22).runtimeSnapshot();
        DefinitionRef asi = namedFeature(cat,fighter.declaredFeaturesByLevel(),6,"Ability Score Improvement");
        var previous = new FeatureAcquisition(new Milestone(fighter.ref(),4,asi),
                new Selection(Map.of(),Map.of(Ability.STRENGTH,2)));
        var state = CharacterState.restore(c,new CharacterRuntimeSnapshot(legacy.character(),legacy.resources(),
                legacy.classLevels(),List.of(previous)),Optional.empty(),cat);
        var key = new Milestone(fighter.ref(),6,asi);
        var before = state.runtimeSnapshot();
        state.advance(5,fighter.ref(),Optional.empty(),Map.of(key,new Selection(Map.of(),Map.of(Ability.STRENGTH,2))));
        equal(20,state.snapshot().abilities().strength()); equal(14,state.snapshot().abilities().dexterity());
        var split = CharacterState.restore(c,before,Optional.empty(),cat);
        split.advance(5,fighter.ref(),Optional.empty(),Map.of(key,new Selection(Map.of(),Map.of(Ability.STRENGTH,1,Ability.DEXTERITY,1))));
        equal(20,split.snapshot().abilities().strength()); equal(15,split.snapshot().abilities().dexterity());
        equal(6,state.level());
        equal(2,state.featureAcquisitions().size());
        equal(Map.of(Ability.STRENGTH,2),state.featureAcquisitions().getLast().selection().abilityIncreases());
        equal(Set.of(asi),state.acquiredFeatureRefs());
    }
    public static void customChoicesValidatePrerequisitesAndPersistEachOccurrence() {
        Campaign c = campaign(RuleMode.CUSTOM_DND);
        DefinitionRef option = ref(), unavailable = ref(), groupRef = ref();
        ChoiceGroup group = new ChoiceGroup(groupRef,1,1,List.of(new ChoiceOption(option,Prerequisite.none()),
                new ChoiceOption(unavailable,new Prerequisite(1,Map.of(Ability.INTELLIGENCE,20),Set.of()))));
        var feature = new FeatureDefinition(ref(),"Astral stance",FeatureKind.CLASS_FEATURE,FeatureSelection.UNSPECIFIED,
                Optional.of(FeatureGrantRule.choices(List.of(group))));
        ClassDefinition cls = customClass(feature);
        CharacterCatalog cat = CharacterCatalog.resolve(c,Optional.of(approved(c,cls,feature)));
        var state = state(c,cat,allocation(cls,1,null),SCORES,900,10,8);
        var key = new Milestone(cls.ref(),2,feature.ref());
        var before = state.runtimeSnapshot();
        reject(() -> state.advance(1,cls.ref(),Optional.empty(),Map.of()));
        reject(() -> state.advanceNumeric(1,cls.ref()));
        reject(() -> state.advance(1,cls.ref(),Optional.empty(),Map.of(key,new Selection(Map.of(groupRef,List.of(unavailable)),Map.of()))));
        reject(() -> state.advance(1,cls.ref(),Optional.empty(),Map.of(key,new Selection(Map.of(groupRef,List.of(ref())),Map.of()))));
        equal(before,state.runtimeSnapshot());
        Selection valid = new Selection(Map.of(groupRef,List.of(option)),Map.of());
        state.advance(1,cls.ref(),Optional.empty(),Map.of(key,valid));
        equal(2,state.level()); equal(14,state.currentHp());
        state.advance(2,cls.ref(),Optional.empty(),Map.of(new Milestone(cls.ref(),3,feature.ref()),valid));
        equal(2,state.runtimeSnapshot().featureAcquisitions().size());
        equal(Set.of(feature.ref()),state.acquiredFeatureRefs());
        var saved = state.runtimeSnapshot();
        equal(saved,CharacterState.restore(c,saved,Optional.empty(),cat).runtimeSnapshot());
    }
    public static void changedUnresolvedChoicesAndNewMulticlassRejectWithoutMutation() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog cat = baseline(c);
        ClassDefinition fighter = named(cat,ClassDefinition.class,"Fighter"), wizard = named(cat,ClassDefinition.class,"Wizard");
        SubclassDefinition champion = named(cat,SubclassDefinition.class,"Champion");
        var state = state(c,cat,allocation(fighter,3,champion.ref()),SCORES,2700,28,14);
        var before = state.runtimeSnapshot();
        equal(false,state.previewAdvancement(fighter.ref(),Optional.empty()).blockers().isEmpty());
        reject(() -> state.advance(3,fighter.ref(),Optional.empty(),Map.of()));
        reject(() -> state.advance(3,wizard.ref(),Optional.empty(),Map.of()));
        equal(before,state.runtimeSnapshot());
    }
    public static void unapprovedFeatureIsNotEquivalentToAutomaticUnlock() {
        Campaign c = campaign(RuleMode.CUSTOM_DND);
        var feature = new FeatureDefinition(ref(),"Action Surge",FeatureKind.CLASS_FEATURE);
        ClassDefinition cls = customClass(feature);
        CharacterCatalog cat = CharacterCatalog.resolve(c,Optional.of(approved(c,cls,feature)));
        var state = state(c,cat,allocation(cls,1,null),SCORES,300,10,8);
        var before = state.runtimeSnapshot();
        reject(() -> state.advance(1,cls.ref(),Optional.empty(),Map.of()));
        equal(before,state.runtimeSnapshot());
    }
    public static void restoreRejectsAcquisitionOutsideClassSchedule() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog cat = baseline(c);
        ClassDefinition fighter = named(cat,ClassDefinition.class,"Fighter");
        var state = state(c,cat,allocation(fighter,1,null),SCORES,300,12,6);
        var before = state.runtimeSnapshot();
        DefinitionRef feature = namedFeature(cat,fighter.declaredFeaturesByLevel(),2,"Action Surge");
        var invalid = new FeatureAcquisition(new Milestone(fighter.ref(),2,feature),Selection.none());
        reject(() -> CharacterState.restore(c,new CharacterRuntimeSnapshot(before.character(),before.resources(),
                before.classLevels(),List.of(invalid)),Optional.empty(),cat));
    }
    public static void customAbilityCapAndModifierResourceUseApprovedRule() {
        Campaign c = campaign(RuleMode.CUSTOM_DND);
        var feature = new FeatureDefinition(ref(),"Astral mastery",FeatureKind.CLASS_FEATURE,FeatureSelection.UNSPECIFIED,
                Optional.of(FeatureGrantRule.abilityIncrease(new FeatureGrantRule.AbilityIncrease(2,25,List.of(List.of(3))))));
        ClassDefinition cls = new ClassDefinition(ref(),"Astral",8,2,0,List.of(Map.of()),Set.of(),0,Set.of(),
                Map.of(2,Set.of(feature.ref())),Optional.of(new ClassNumericProgression(1,List.of(
                        new Row(1,Map.of(),Map.of("astral.uses",Ability.CHARISMA),Optional.empty(),Set.of("astral.uses"),false),
                        new Row(2,Map.of(),Map.of("astral.uses",Ability.CHARISMA),Optional.empty(),Set.of("astral.uses"),true)))));
        CharacterCatalog cat = CharacterCatalog.resolve(c,Optional.of(approved(c,cls,feature)));
        var st = state(c,cat,allocation(cls,1,null),new AbilityScores(14,14,14,14,14,20),300,10,8);
        var pool = CharacterCapacity.metricResourceRef(cls.ref(),"astral.uses");
        st.spendResource(pool,2);
        var key = new Milestone(cls.ref(),2,feature.ref());
        st.advance(1,cls.ref(),Optional.empty(),Map.of(key,new Selection(Map.of(),Map.of(Ability.CHARISMA,3))));
        equal(23,st.snapshot().abilities().charisma());
        equal(4,st.resourceAvailable(pool)); // capacity 5 -> 6, two uses remain spent
        var capped = state(c,cat,allocation(cls,1,null),new AbilityScores(14,14,14,14,14,24),300,10,8);
        var before = capped.runtimeSnapshot();
        reject(() -> capped.advance(1,cls.ref(),Optional.empty(),Map.of(key,new Selection(Map.of(),Map.of(Ability.CHARISMA,3)))));
        equal(before,capped.runtimeSnapshot());
    }
    public static void hpOverflowAfterAbilityIncreaseRejectsAllGrants() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog cat = baseline(c);
        ClassDefinition monk = named(cat,ClassDefinition.class,"Monk");
        SubclassDefinition sub = named(cat,SubclassDefinition.class,"Warrior of the Open Hand");
        var state = state(c,cat,allocation(monk,3,sub.ref()),SCORES,2700,Integer.MAX_VALUE-7,12);
        DefinitionRef asi = namedFeature(cat,monk.declaredFeaturesByLevel(),4,"Ability Score Improvement");
        var before = state.runtimeSnapshot();
        reject(() -> state.advance(3,monk.ref(),Optional.empty(),Map.of(new Milestone(monk.ref(),4,asi),
                new Selection(Map.of(),Map.of(Ability.CONSTITUTION,2)))));
        equal(before,state.runtimeSnapshot());
    }
    public static void spellGrowthWithoutNamedMilestoneStillRequiresResolution() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog cat = baseline(c);
        ClassDefinition wizard = named(cat,ClassDefinition.class,"Wizard");
        SubclassDefinition sub = named(cat,SubclassDefinition.class,"Evoker");
        var st = state(c,cat,allocation(wizard,6,sub.ref()),SCORES,23000,32,16);
        var before = st.runtimeSnapshot();
        equal(false,st.previewAdvancement(wizard.ref(),Optional.empty()).blockers().isEmpty());
        reject(() -> st.advance(6,wizard.ref(),Optional.empty(),Map.of()));
        equal(before,st.runtimeSnapshot());
    }
    public static void main(String[] args) {
        List<Runnable> tests = List.of(CharacterGrantChecks::fighterAdvancesAndAcquiresVerifiedUnlocks,
                CharacterGrantChecks::subclassSelectionGrantsOnlySelectedSubclassFeatures,
                CharacterGrantChecks::abilityIncreaseRecalculatesConstitutionHpForEveryLevel,
                CharacterGrantChecks::recurringAbilityIncreaseHasDistinctMilestonesAndEnforcesCap,
                CharacterGrantChecks::customChoicesValidatePrerequisitesAndPersistEachOccurrence,
                CharacterGrantChecks::changedUnresolvedChoicesAndNewMulticlassRejectWithoutMutation,
                CharacterGrantChecks::unapprovedFeatureIsNotEquivalentToAutomaticUnlock,
                CharacterGrantChecks::restoreRejectsAcquisitionOutsideClassSchedule,
                CharacterGrantChecks::customAbilityCapAndModifierResourceUseApprovedRule,
                CharacterGrantChecks::hpOverflowAfterAbilityIncreaseRejectsAllGrants,
                CharacterGrantChecks::spellGrowthWithoutNamedMilestoneStillRequiresResolution);
        tests.forEach(Runnable::run);
        System.out.println("CharacterGrantChecks: "+tests.size()+"/"+tests.size()+" passed");
    }
}
