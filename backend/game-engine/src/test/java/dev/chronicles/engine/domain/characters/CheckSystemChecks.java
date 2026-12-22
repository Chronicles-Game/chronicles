package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.checks.*;
import dev.chronicles.engine.domain.characters.modifiers.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.dice.*;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;
import static dev.chronicles.engine.domain.characters.Ability.*;
import static dev.chronicles.engine.domain.characters.ProficiencyRank.*;
import static dev.chronicles.engine.domain.checks.CheckRequest.Kind.*;
import static dev.chronicles.engine.domain.checks.CheckService.ResolutionMethod.*;

public final class CheckSystemChecks {
    private static final class Script implements DiceRandom {
        private final int[] faces;
        private int calls;
        Script(int... faces) { this.faces = faces; }
        public int nextFace(int sides) {
            if (calls >= faces.length) throw new AssertionError("Unexpected random draw");
            int face = faces[calls++];
            if (face < 1 || face > sides) throw new AssertionError("Bad test fixture");
            return face;
        }
        CheckService service() { return new CheckService(new DiceService(this)); }
    }
    private record CreatureFixture(Campaign campaign, CharacterCatalog catalog, CreatureInstance creature) {
        CheckSubject subject(Map<DefinitionRef,ProficiencyRank> ranks) {
            return CheckSubject.fromCreature(campaign,catalog,creature,new AbilityScores(16,14,10,12,8,6),2,ranks);
        }
        DefinitionRef skill(String name) { return named(catalog,SkillDefinition.class,name).ref(); }
        DefinitionRef tool(String name) { return named(catalog,TrainingDefinition.class,name).ref(); }
    }
    private static CreatureFixture creature() {
        var c=campaign(RuleMode.STRICT_DND);
        return new CreatureFixture(c,baseline(c),new CreatureInstance(UUID.randomUUID(),c.id(),ref(),"Guard",new HitPoints(10,10,0)));
    }
    private static CheckRequest check(Ability a, int dc) {
        return new CheckRequest(ABILITY_CHECK,a,Optional.empty(),Optional.empty(),dc);
    }
    private static CheckRequest skill(Ability a,DefinitionRef s,int dc) {
        return new CheckRequest(ABILITY_CHECK,a,Optional.of(s),Optional.empty(),dc);
    }
    private static CheckRequest save(Ability a,int dc) {
        return new CheckRequest(SAVING_THROW,a,Optional.empty(),Optional.empty(),dc);
    }
    private static ModifierBundle bundle(CheckSubject s,Modifier... modifiers) {
        return new ModifierBundle(new ModifierSource(s.campaign().id(),s.id(),UUID.randomUUID(),
                ModifierSource.Kind.ACTIVE_EFFECT,ref()),Optional.empty(),0,0,List.of(modifiers));
    }
    private static Modifier.Numeric add(String id,ModifierTarget t,int amount) {
        return new Modifier.Numeric(id,t,ModifierCondition.ALWAYS,Modifier.Operation.ADD,amount,0);
    }
    private static Modifier.RollTrait trait(String id,ModifierTarget t,Modifier.Trait trait) {
        return new Modifier.RollTrait(id,t,ModifierCondition.ALWAYS,trait);
    }
    private static CheckResult roll(Script rng,CheckSubject s,CheckRequest r) {
        return rng.service().resolve(s,r,Set.of(),List.of(),ROLL);
    }

    public static void plainChecksMeetDcAndNaturalFacesDoNotOverrideTotals() {
        var s=creature().subject(Map.of());
        var rng=new Script(12,20,1,1);
        var at=roll(rng,s,check(STRENGTH,15));
        equal(true,at.success()); equal(OptionalLong.of(15),at.total());
        equal(false,roll(rng,s,check(CHARISMA,30)).success());
        equal(true,roll(rng,s,check(STRENGTH,4)).success());
        equal(true,roll(rng,s,check(CHARISMA,-1)).success());
        equal(4,rng.calls);
        equal(s.id(),at.subjectId());
    }
    public static void characterUsesPinnedCustomSkillAndAlternativeAbilityWithoutChangingState() {
        var state=CharacterCreationPipelineChecks.completedCustomCharacter();
        var before=state.runtimeSnapshot();
        var navigation=state.projectionCatalog().orElseThrow().definitions(SkillDefinition.class).stream()
                .filter(s->s.name().equals("Astral Navigation")).findFirst().orElseThrow().ref();
        var s=CheckSubject.fromCharacter(state);
        var rng=new Script(10,10,10);
        var normal=roll(rng,s,skill(INTELLIGENCE,navigation,14));
        equal(true,normal.success()); equal(PROFICIENT,normal.rank()); equal(OptionalLong.of(14),normal.total());
        // CHA 8 (-1) + proficiency 2 + 10
        equal(OptionalLong.of(11),roll(rng,s,skill(CHARISMA,navigation,12)).total());
        equal(OptionalLong.of(14),roll(rng,s,save(STRENGTH,14)).total());
        equal(before,state.runtimeSnapshot());
    }
    public static void creatureExpertiseAndToolSkillAdvantageNeverDoubleCountProficiency() {
        var f=creature();
        var skill=f.skill("Sleight of Hand"); var tool=f.tool("Thieves' Tools");
        var s=f.subject(Map.of(skill,EXPERTISE,tool,PROFICIENT));
        var request=new CheckRequest(ABILITY_CHECK,DEXTERITY,Optional.of(skill),Optional.of(tool),20);
        var rng=new Script(5,14,8);
        var result=roll(rng,s,request);
        equal(EXPERTISE,result.rank()); equal(RollMode.ADVANTAGE,result.mode());
        equal(OptionalLong.of(20),result.total()); equal(true,result.toolSkillAdvantage());
        var onlyTool=new CheckRequest(ABILITY_CHECK,DEXTERITY,Optional.empty(),Optional.of(tool),12);
        equal(OptionalLong.of(12),roll(rng,s,onlyTool).total());
        equal(3,rng.calls);
    }
    public static void sourcesCancelAndExtraDiceAndEffectiveAbilityAreAppliedOnce() {
        var f=creature(); var athletics=f.skill("Athletics");
        var s=f.subject(Map.of(athletics,PROFICIENT));
        var b=bundle(s,add("score",ModifierTarget.ability(STRENGTH),2),
                add("specific",ModifierTarget.skill(athletics),1),
                add("check",ModifierTarget.ABILITY_CHECK,2),
                trait("adv",ModifierTarget.ABILITY_CHECK,Modifier.Trait.ADVANTAGE),
                trait("adv-two",ModifierTarget.skill(athletics),Modifier.Trait.ADVANTAGE),
                trait("dis",ModifierTarget.D20_TEST,Modifier.Trait.DISADVANTAGE),
                new Modifier.ExtraDice("extra",ModifierTarget.D20_TEST,ModifierCondition.ALWAYS,new DiceTerm(1,4)));
        var rng=new Script(10,3);
        var result=rng.service().resolve(s,skill(STRENGTH,athletics,22),Set.of(),List.of(b),ROLL);
        equal(RollMode.NORMAL,result.mode()); equal(9,result.modifiers().value());
        equal(OptionalLong.of(22),result.total()); equal(true,result.success()); equal(2,rng.calls);
        equal(6,result.modifiers().contributions().size());
    }
    public static void savesUseSeparateProficiencyAndTargets() {
        var f=creature(); var s=f.subject(Map.of(OfficialTrainingCatalog.savingThrowRef(DEXTERITY),PROFICIENT));
        var b=bundle(s,add("save",ModifierTarget.savingThrow(DEXTERITY),3),add("wrong",ModifierTarget.ABILITY_CHECK,100));
        var rng=new Script(10,10);
        var dex=rng.service().resolve(s,save(DEXTERITY,17),Set.of(),List.of(b),ROLL);
        equal(OptionalLong.of(17),dex.total()); equal(true,dex.success());
        equal(OptionalLong.of(10),roll(rng,s,save(CONSTITUTION,11)).total());
    }
    public static void forcedAndVoluntaryFailureDoNotDrawDice() {
        var s=creature().subject(Map.of()); var rng=new Script();
        var forced=rng.service().resolve(s,check(STRENGTH,1),Set.of(),List.of(),AUTOMATIC_FAILURE);
        equal(false,forced.success()); equal(OptionalLong.empty(),forced.total()); equal(AUTOMATIC_FAILURE,forced.method());
        var voluntary=rng.service().resolve(s,save(STRENGTH,1),Set.of(),List.of(),VOLUNTARY_FAILURE);
        equal(false,voluntary.success()); equal(Optional.empty(),voluntary.roll());
        reject(()->rng.service().resolve(s,check(STRENGTH,1),Set.of(),List.of(),VOLUNTARY_FAILURE));
        equal(0,rng.calls);
    }
    public static void passivePerceptionUsesFixedContextWithoutDrawingDice() {
        var f=creature(); var s=f.subject(Map.of(f.skill("Perception"),PROFICIENT));
        var rng=new Script();
        equal(11,rng.service().passivePerception(s,Set.of(),List.of()).score());
        var adv=bundle(s,trait("adv",ModifierTarget.skill(f.skill("Perception")),Modifier.Trait.ADVANTAGE),
                add("wisdom",ModifierTarget.ability(WISDOM),2),add("bonus",ModifierTarget.ABILITY_CHECK,2));
        equal(19,rng.service().passivePerception(s,Set.of(),List.of(adv)).score());
        var dis=bundle(s,trait("dis",ModifierTarget.ABILITY_CHECK,Modifier.Trait.DISADVANTAGE));
        equal(6,rng.service().passivePerception(s,Set.of(),List.of(dis)).score());
        equal(14,rng.service().passivePerception(s,Set.of(),List.of(adv,dis)).score());
        var extra=bundle(s,new Modifier.ExtraDice("extra",ModifierTarget.ABILITY_CHECK,ModifierCondition.ALWAYS,new DiceTerm(1,4)));
        reject(()->rng.service().passivePerception(s,Set.of(),List.of(extra)));
        equal(0,rng.calls);
    }
    public static void wrongScopeAndUnknownRevisionFailBeforeRandomness() {
        var f=creature(); var s=f.subject(Map.of()); var rng=new Script();
        var bad=new DefinitionRef(f.skill("Athletics").id(),2);
        reject(()->roll(rng,s,skill(STRENGTH,bad,15)));
        reject(()->f.subject(Map.of(bad,PROFICIENT)));
        reject(()->f.subject(Map.of(f.skill("Athletics"),NONE)));
        var foreign=creature().subject(Map.of());
        reject(()->rng.service().resolve(s,check(STRENGTH,15),Set.of(),
                List.of(bundle(foreign,add("bad",ModifierTarget.D20_TEST,3))),ROLL));
        var custom=new ModifierBundle(new ModifierSource(s.campaign().id(),s.id(),UUID.randomUUID(),
                ModifierSource.Kind.HOMEBREW,ref()),Optional.empty(),0,0,List.of(add("bad",ModifierTarget.D20_TEST,3)));
        reject(()->rng.service().resolve(s,check(STRENGTH,15),Set.of(),List.of(custom),ROLL));
        reject(()->new CheckRequest(SAVING_THROW,STRENGTH,Optional.of(f.skill("Athletics")),Optional.empty(),10));
        equal(0,rng.calls);
    }
    public static void toolAdvantageCancelsDisadvantageAndHalfRankDoesNotQualify() {
        var f=creature(); var skill=f.skill("Sleight of Hand"); var tool=f.tool("Thieves' Tools");
        var request=new CheckRequest(ABILITY_CHECK,DEXTERITY,Optional.of(skill),Optional.of(tool),15);
        var skilled=f.subject(Map.of(skill,PROFICIENT,tool,PROFICIENT));
        var dis=bundle(skilled,trait("dis",ModifierTarget.tool(tool),Modifier.Trait.DISADVANTAGE),
                add("toolbonus",ModifierTarget.tool(tool),1));
        var rng=new Script(10,10);
        var result=rng.service().resolve(skilled,request,Set.of(),List.of(dis),ROLL);
        equal(RollMode.NORMAL,result.mode()); equal(OptionalLong.of(15),result.total());
        var half=f.subject(Map.of(skill,HALF,tool,PROFICIENT));
        var other=roll(rng,half,request);
        equal(false,other.toolSkillAdvantage()); equal(OptionalLong.of(14),other.total());
        equal(2,rng.calls);
    }
    public static void halfProficiencyRoundsDownAndContextFactsGateModifiers() {
        var f=creature(); var s=f.subject(Map.of(f.skill("Athletics"),HALF));
        var b=bundle(s,new Modifier.Numeric("climb",ModifierTarget.skill(f.skill("Athletics")),
                new ModifierCondition(Set.of("climbing"),Set.of()),Modifier.Operation.ADD,3,0));
        var rng=new Script(10,10);
        var request=skill(STRENGTH,f.skill("Athletics"),17);
        equal(OptionalLong.of(14),rng.service().resolve(s,request,Set.of(),List.of(b),ROLL).total());
        equal(OptionalLong.of(17),rng.service().resolve(s,request,Set.of("climbing"),List.of(b),ROLL).total());
        equal(2,rng.calls);
    }
    public static void legacyUnknownTrainingFailsClosedAndDoesNotInventSkillRanks() {
        var f=creature();
        var character=new PlayerCharacter(UUID.randomUUID(),f.campaign().id(),"Legacy",
                new AbilityScores(10,10,10,10,10,10),new HitPoints(8,8,0),
                new CharacterProgression(1,0),new dev.chronicles.engine.domain.inventory.Inventory(f.campaign().id(),List.of()));
        var state=CharacterState.restore(f.campaign(),character,Optional.empty());
        var subject=CheckSubject.fromCharacter(state);
        var rng=new Script(10);
        equal(OptionalLong.of(10),roll(rng,subject,check(INTELLIGENCE,10)).total());
        reject(()->roll(rng,subject,skill(INTELLIGENCE,f.skill("History"),10)));
        reject(()->roll(rng,subject,save(INTELLIGENCE,10)));
        equal(1,rng.calls);
    }
    public static void catalogAndCreatureScopeAndToolTypeAreChecked() {
        var f=creature(); var other=creature(); var rng=new Script();
        reject(()->CheckSubject.fromCreature(f.campaign(),other.catalog(),f.creature(),
                new AbilityScores(10,10,10,10,10,10),2,Map.of()));
        reject(()->CheckSubject.fromCreature(f.campaign(),f.catalog(),other.creature(),
                new AbilityScores(10,10,10,10,10,10),2,Map.of()));
        var weapon=f.tool("Rapier");
        reject(()->f.subject(Map.of(weapon,PROFICIENT)));
        var subject=f.subject(Map.of());
        reject(()->roll(rng,subject,new CheckRequest(ABILITY_CHECK,DEXTERITY,Optional.empty(),Optional.of(weapon),10)));
        equal(0,rng.calls);
    }
    public static void main(String[] args) {
        var tests=List.<Runnable>of(CheckSystemChecks::plainChecksMeetDcAndNaturalFacesDoNotOverrideTotals,
                CheckSystemChecks::characterUsesPinnedCustomSkillAndAlternativeAbilityWithoutChangingState,
                CheckSystemChecks::creatureExpertiseAndToolSkillAdvantageNeverDoubleCountProficiency,
                CheckSystemChecks::sourcesCancelAndExtraDiceAndEffectiveAbilityAreAppliedOnce,
                CheckSystemChecks::savesUseSeparateProficiencyAndTargets,
                CheckSystemChecks::forcedAndVoluntaryFailureDoNotDrawDice,
                CheckSystemChecks::passivePerceptionUsesFixedContextWithoutDrawingDice,
                CheckSystemChecks::wrongScopeAndUnknownRevisionFailBeforeRandomness,
                CheckSystemChecks::toolAdvantageCancelsDisadvantageAndHalfRankDoesNotQualify,
                CheckSystemChecks::halfProficiencyRoundsDownAndContextFactsGateModifiers,
                CheckSystemChecks::legacyUnknownTrainingFailsClosedAndDoesNotInventSkillRanks,
                CheckSystemChecks::catalogAndCreatureScopeAndToolTypeAreChecked);
        for (Runnable test:tests) test.run();
        System.out.println("CheckSystemChecks: "+tests.size()+"/"+tests.size()+" passed");
    }
}
