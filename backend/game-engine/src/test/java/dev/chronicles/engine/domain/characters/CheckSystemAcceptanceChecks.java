package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.modifiers.*;
import dev.chronicles.engine.domain.checks.*;
import dev.chronicles.engine.domain.dice.*;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;
import static dev.chronicles.engine.domain.characters.Ability.*;
import static dev.chronicles.engine.domain.checks.CheckRequest.Kind.*;
import static dev.chronicles.engine.domain.checks.CheckService.ResolutionMethod.*;

public final class CheckSystemAcceptanceChecks {
    private static final class Script implements DiceRandom {
        final int[] faces; int calls;
        Script(int... faces) { this.faces=faces; }
        public int nextFace(int sides) {
            if(calls>=faces.length) throw new AssertionError("Unexpected RNG call");
            int face=faces[calls++];
            if(face<1||face>sides) throw new AssertionError("Bad fixture");
            return face;
        }
        CheckService service() { return new CheckService(new DiceService(this)); }
    }
    private static ModifierBundle bundle(CheckSubject subject,Modifier... modifiers) {
        return new ModifierBundle(new ModifierSource(subject.campaign().id(),subject.id(),UUID.randomUUID(),
                ModifierSource.Kind.ACTIVE_EFFECT,ref()),Optional.empty(),0,0,List.of(modifiers));
    }
    private static Modifier.Numeric add(String id,ModifierTarget target,int amount) {
        return new Modifier.Numeric(id,target,ModifierCondition.ALWAYS,Modifier.Operation.ADD,amount,0);
    }
    public static void realCharacterCheckRetainsAllCalculationComponentsWithoutMutation() {
        var character=CharacterCreationPipelineChecks.completedCustomCharacter();
        var before=character.runtimeSnapshot();
        var subject=CheckSubject.fromCharacter(character);
        var skill=subject.requireCatalog().definitions(SkillDefinition.class).stream()
                .filter(s->s.name().equals("Astral Navigation")).findFirst().orElseThrow().ref();
        var b=bundle(subject,add("int",ModifierTarget.ability(INTELLIGENCE),2),
                add("check",ModifierTarget.skill(skill),1),
                new Modifier.ExtraDice("die",ModifierTarget.D20_TEST,ModifierCondition.ALWAYS,new DiceTerm(1,4)));
        var request=new CheckRequest(ABILITY_CHECK,INTELLIGENCE,Optional.of(skill),Optional.empty(),18);
        var rng=new Script(10,3);
        var result=rng.service().resolve(subject,request,Set.of(),List.of(b),ROLL);
        var calc=result.calculation().orElseThrow();
        equal(INTELLIGENCE,calc.ability()); equal(14,calc.abilityScore().base()); equal(16,calc.abilityScore().value());
        equal(3,calc.abilityModifier()); equal(2,calc.proficiencyBonus()); equal(2,calc.proficiencyContribution());
        equal(ProficiencyRank.PROFICIENT,calc.rank()); equal(5,calc.roll().base()); equal(6,calc.roll().value());
        equal(b.source(),calc.abilityScore().contributions().getFirst().source());
        equal(2,calc.roll().contributions().size());
        equal(calc.roll(),result.modifiers()); equal(OptionalLong.of(19),result.total()); equal(true,result.success());
        equal(2,rng.calls); equal(before,character.runtimeSnapshot());
    }
    public static void passiveAndActiveUseSameFixedContextAndBreakdown() {
        var character=CharacterCreationPipelineChecks.completedCustomCharacter();
        var subject=CheckSubject.fromCharacter(character);
        var b=bundle(subject,add("wis",ModifierTarget.ability(WISDOM),2),add("per",ModifierTarget.skill(subject.perceptionRef()),2));
        var rng=new Script(10);
        var passive=rng.service().passivePerception(subject,Set.of(),List.of(b));
        equal(13,passive.score()); equal(0,rng.calls);
        var active=rng.service().resolve(subject,new CheckRequest(ABILITY_CHECK,WISDOM,Optional.of(subject.perceptionRef()),
                Optional.empty(),13),Set.of(),List.of(b),ROLL);
        equal(OptionalLong.of(13),active.total()); equal(true,active.success());
        equal(active.calculation(),passive.calculation());
        equal(12,passive.calculation().orElseThrow().abilityScore().value());
        equal(1,rng.calls);
    }
    public static void allSixAbilitiesAndSavesUseCorrectDistinctRanks() {
        var campaign=campaign(RuleMode.STRICT_DND); var catalog=baseline(campaign);
        var npc=new CreatureInstance(UUID.randomUUID(),campaign.id(),ref(),"Scout",new HitPoints(8,8,0));
        var subject=CheckSubject.fromCreature(campaign,catalog,npc,new AbilityScores(7,10,13,16,19,20),3,
                Map.of(OfficialTrainingCatalog.savingThrowRef(STRENGTH),ProficiencyRank.PROFICIENT,
                       OfficialTrainingCatalog.savingThrowRef(INTELLIGENCE),ProficiencyRank.PROFICIENT));
        var rng=new Script(10,10,10,10,10,10,10,10,10,10,10,10);
        var checks=new ArrayList<Long>(); var saves=new ArrayList<Long>();
        for(var ability:Ability.values()) {
            var a=rng.service().resolve(subject,new CheckRequest(ABILITY_CHECK,ability,Optional.empty(),Optional.empty(),10),
                    Set.of(),List.of(),ROLL);
            var s=rng.service().resolve(subject,new CheckRequest(SAVING_THROW,ability,Optional.empty(),Optional.empty(),10),
                    Set.of(),List.of(),ROLL);
            checks.add(a.total().orElseThrow()); saves.add(s.total().orElseThrow());
            equal(ability,s.calculation().orElseThrow().ability()); equal(ability,a.calculation().orElseThrow().ability());
        }
        equal(List.of(8L,10L,11L,13L,14L,15L),checks);
        equal(List.of(11L,10L,11L,16L,14L,15L),saves);
        equal(12,rng.calls);
    }
    public static void checkResultRejectsMismatchedCalculationEvidence() {
        var character=CharacterCreationPipelineChecks.completedCustomCharacter();
        var subject=CheckSubject.fromCharacter(character);
        var rng=new Script(10,10);
        var first=rng.service().resolve(subject,new CheckRequest(ABILITY_CHECK,STRENGTH,Optional.empty(),Optional.empty(),13),
                Set.of(),List.of(),ROLL);
        var other=rng.service().resolve(subject,new CheckRequest(ABILITY_CHECK,CONSTITUTION,Optional.empty(),Optional.empty(),13),
                Set.of(),List.of(),ROLL);
        reject(()->new CheckResult(first.campaignId(),first.subjectId(),first.rules(),first.request(),first.rank(),first.modifiers(),
                first.mode(),first.toolSkillAdvantage(),first.method(),first.roll(),first.outcomeRule(),other.calculation()));
        // Legacy internal constructor does not pretend to know missing provenance.
        var legacy=new CheckResult(first.campaignId(),first.subjectId(),first.rules(),first.request(),first.rank(),first.modifiers(),
                first.mode(),first.toolSkillAdvantage(),first.method(),first.roll(),first.outcomeRule());
        equal(Optional.empty(),legacy.calculation()); equal(first.total(),legacy.total()); equal(first.success(),legacy.success());
    }
    public static void main(String[] args) {
        var checks=List.<Runnable>of(CheckSystemAcceptanceChecks::realCharacterCheckRetainsAllCalculationComponentsWithoutMutation,
                CheckSystemAcceptanceChecks::passiveAndActiveUseSameFixedContextAndBreakdown,
                CheckSystemAcceptanceChecks::allSixAbilitiesAndSavesUseCorrectDistinctRanks,
                CheckSystemAcceptanceChecks::checkResultRejectsMismatchedCalculationEvidence);
        for(var check:checks) check.run();
        System.out.println("CheckSystemAcceptanceChecks: "+checks.size()+"/"+checks.size()+" passed");
    }
}
