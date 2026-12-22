package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.checks.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.dice.*;
import dev.chronicles.engine.domain.rules.*;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;
import static dev.chronicles.engine.domain.characters.Ability.*;
import static dev.chronicles.engine.domain.checks.CheckRequest.Kind.*;
import static dev.chronicles.engine.domain.checks.CheckService.ResolutionMethod.*;
import static dev.chronicles.engine.domain.checks.CheckOutcomeRule.Comparison.*;
import static dev.chronicles.engine.domain.checks.CheckOutcomeRule.Outcome.*;

public final class CustomCheckRuleChecks {
    private static final class Script implements DiceRandom {
        final int[] faces;
        int calls;
        Script(int... faces) { this.faces=faces; }
        @Override public int nextFace(int sides) {
            if(calls>=faces.length) throw new AssertionError("Unexpected random draw");
            int face=faces[calls++];
            if(face<1 || face>sides) throw new AssertionError("Bad scripted face");
            return face;
        }
        CheckService service() { return new CheckService(new DiceService(this)); }
    }
    private static CheckSubject subject(Campaign c) {
        var creature=new CreatureInstance(UUID.randomUUID(),c.id(),ref(),"Custom creature",new HitPoints(8,8,0));
        return CheckSubject.fromCreature(c,baseline(c),creature,new AbilityScores(10,10,10,10,10,10),2,Map.of());
    }
    private static CheckOutcomeRule rule(CheckOutcomeRule.Comparison comparison,Map<Integer,CheckOutcomeRule.Outcome> overrides) {
        return new CheckOutcomeRule(ref(),"Example rule",Set.of(ABILITY_CHECK),comparison,overrides);
    }
    private static ApprovedCheckRuleContent content(Campaign c, CheckOutcomeRule... rules) {
        return new ApprovedCheckRuleContent(c.id(),c.settings().rules(),List.of(rules));
    }
    private static CheckRequest request(CheckRequest.Kind kind,int dc,Optional<DefinitionRef> rule) {
        return new CheckRequest(kind,STRENGTH,Optional.empty(),Optional.empty(),dc,rule);
    }
    private static CheckResult resolve(Script rng,CheckSubject s,CheckRequest r,CheckRuleCatalog catalog) {
        return rng.service().resolve(s,r,Set.of(),List.of(),ROLL,catalog);
    }

    public static void customComparatorIsExplicitAndDoesNotChangeUnselectedDefault() {
        var c=campaign(RuleMode.CUSTOM_DND); var s=subject(c);
        var rule=rule(GREATER_THAN,Map.of());
        var catalog=CheckRuleCatalog.resolve(c,content(c,rule));
        var rng=new Script(15,16,15,15);
        var chosen=request(ABILITY_CHECK,15,Optional.of(rule.ref()));
        var at=resolve(rng,s,chosen,catalog);
        equal(false,at.success());
        equal(Optional.of(rule),at.outcomeRule()); equal(OptionalLong.of(15),at.total());
        equal(true,resolve(rng,s,chosen,catalog).success());
        var normal=request(ABILITY_CHECK,15,Optional.empty());
        equal(true,resolve(rng,s,normal,catalog).success());
        equal(true,rng.service().resolve(s,normal,Set.of(),List.of(),ROLL).success());
        equal(4,rng.calls);
    }
    public static void faceOverridesUseSelectedD20AndNotTotalOrDiscardedDie() {
        var c=campaign(RuleMode.CUSTOM_DND); var s=subject(c);
        var rule=rule(AT_LEAST,Map.of(1,FAILURE,20,SUCCESS));
        var catalog=CheckRuleCatalog.resolve(c,content(c,rule));
        var rng=new Script(1,20,1,10,20,10,10);
        equal(false,resolve(rng,s,request(ABILITY_CHECK,0,Optional.of(rule.ref())),catalog).success());
        equal(true,resolve(rng,s,request(ABILITY_CHECK,50,Optional.of(rule.ref())),catalog).success());
        var source=new dev.chronicles.engine.domain.characters.modifiers.ModifierSource(c.id(),s.id(),UUID.randomUUID(),
                dev.chronicles.engine.domain.characters.modifiers.ModifierSource.Kind.CIRCUMSTANCE,ref());
        var condition=dev.chronicles.engine.domain.characters.modifiers.ModifierCondition.ALWAYS;
        var target=dev.chronicles.engine.domain.characters.modifiers.ModifierTarget.ABILITY_CHECK;
        var adv=new dev.chronicles.engine.domain.characters.modifiers.ModifierBundle(source,Optional.empty(),0,0,List.of(
                new dev.chronicles.engine.domain.characters.modifiers.Modifier.RollTrait("adv",target,condition,
                        dev.chronicles.engine.domain.characters.modifiers.Modifier.Trait.ADVANTAGE)));
        var dis=new dev.chronicles.engine.domain.characters.modifiers.ModifierBundle(source,Optional.empty(),0,0,List.of(
                new dev.chronicles.engine.domain.characters.modifiers.Modifier.RollTrait("dis",target,condition,
                        dev.chronicles.engine.domain.characters.modifiers.Modifier.Trait.DISADVANTAGE)));
        var avoided=rng.service().resolve(s,request(ABILITY_CHECK,10,Optional.of(rule.ref())),Set.of(),List.of(adv),ROLL,catalog);
        equal(true,avoided.success()); equal(10,avoided.roll().orElseThrow().effectiveD20Face());
        var discarded=rng.service().resolve(s,request(ABILITY_CHECK,15,Optional.of(rule.ref())),Set.of(),List.of(dis),ROLL,catalog);
        equal(false,discarded.success()); equal(10,discarded.roll().orElseThrow().effectiveD20Face());
        var plus=new dev.chronicles.engine.domain.characters.modifiers.ModifierBundle(source,Optional.empty(),0,0,List.of(
                new dev.chronicles.engine.domain.characters.modifiers.Modifier.Numeric("plus",target,condition,
                        dev.chronicles.engine.domain.characters.modifiers.Modifier.Operation.ADD,10,0)));
        var total20=rng.service().resolve(s,request(ABILITY_CHECK,50,Optional.of(rule.ref())),Set.of(),List.of(plus),ROLL,catalog);
        equal(OptionalLong.of(20),total20.total()); equal(false,total20.success());
        equal(7,rng.calls);
    }
    public static void thresholdComparisonsUseSignedLongTotalsAndInclusiveBoundaries() {
        var c=campaign(RuleMode.CUSTOM_DND); var s=subject(c);
        var all=List.of(rule(AT_LEAST,Map.of()),rule(GREATER_THAN,Map.of()),rule(AT_MOST,Map.of()),
                rule(LESS_THAN,Map.of()),rule(EQUAL,Map.of()),rule(NOT_EQUAL,Map.of()));
        var catalog=CheckRuleCatalog.resolve(c,new ApprovedCheckRuleContent(c.id(),c.settings().rules(),all));
        var rng=new Script(10,10,10,10,10,10,10);
        var values=all.stream().map(r->resolve(rng,s,request(ABILITY_CHECK,10,Optional.of(r.ref())),catalog).success()).toList();
        equal(List.of(true,false,true,false,true,false),values);
        var source=new dev.chronicles.engine.domain.characters.modifiers.ModifierSource(c.id(),s.id(),UUID.randomUUID(),
                dev.chronicles.engine.domain.characters.modifiers.ModifierSource.Kind.CIRCUMSTANCE,ref());
        var big=new dev.chronicles.engine.domain.characters.modifiers.ModifierBundle(source,Optional.empty(),0,0,List.of(
                new dev.chronicles.engine.domain.characters.modifiers.Modifier.Numeric("big",
                        dev.chronicles.engine.domain.characters.modifiers.ModifierTarget.ABILITY_CHECK,
                        dev.chronicles.engine.domain.characters.modifiers.ModifierCondition.ALWAYS,
                        dev.chronicles.engine.domain.characters.modifiers.Modifier.Operation.ADD,Integer.MAX_VALUE,0)));
        var large=rng.service().resolve(s,request(ABILITY_CHECK,Integer.MAX_VALUE,Optional.of(all.get(1).ref())),
                Set.of(),List.of(big),ROLL,catalog);
        equal(OptionalLong.of(2147483657L),large.total()); equal(true,large.success());
        equal(7,rng.calls);
    }
    public static void unapprovedUnknownWrongRevisionAndWrongKindFailBeforeDice() {
        var c=campaign(RuleMode.CUSTOM_DND); var s=subject(c); var r=rule(AT_LEAST,Map.of());
        var catalog=CheckRuleCatalog.resolve(c,content(c,r)); var rng=new Script();
        var valid=request(ABILITY_CHECK,10,Optional.of(r.ref()));
        reject(()->rng.service().resolve(s,valid,Set.of(),List.of(),ROLL));
        reject(()->resolve(rng,s,request(ABILITY_CHECK,10,Optional.of(ref())),catalog));
        reject(()->resolve(rng,s,request(ABILITY_CHECK,10,Optional.of(new DefinitionRef(r.ref().id(),2))),catalog));
        reject(()->resolve(rng,s,request(SAVING_THROW,10,Optional.of(r.ref())),catalog));
        equal(0,rng.calls);
    }
    public static void strictCampaignCannotAdmitOrExecuteCustomOutcomeRules() {
        var strict=campaign(RuleMode.STRICT_DND); var custom=campaign(RuleMode.CUSTOM_DND);
        var s=subject(strict); var r=rule(AT_LEAST,Map.of(20,SUCCESS)); var rng=new Script(20);
        reject(()->CheckRuleCatalog.resolve(strict,content(strict,r)));
        var rules=CheckRuleCatalog.resolve(custom,content(custom,r));
        reject(()->resolve(rng,s,request(ABILITY_CHECK,50,Optional.of(r.ref())),rules));
        reject(()->rng.service().resolve(s,request(ABILITY_CHECK,50,Optional.of(r.ref())),Set.of(),List.of(),ROLL));
        equal(false,rng.service().resolve(s,request(ABILITY_CHECK,50,Optional.empty()),Set.of(),List.of(),ROLL).success());
        equal(1,rng.calls);
    }
    public static void scopesAndDuplicateIdentitiesAreRejected() {
        var c=campaign(RuleMode.CUSTOM_DND); var other=campaign(RuleMode.CUSTOM_DND); var r=rule(AT_LEAST,Map.of());
        reject(()->CheckRuleCatalog.resolve(c,content(other,r)));
        var wrong=new ApprovedCheckRuleContent(c.id(),new RuleSetRef(c.settings().rules().id(),"wrong-revision",RuleMode.CUSTOM_DND),List.of(r));
        reject(()->CheckRuleCatalog.resolve(c,wrong));
        reject(()->CheckRuleCatalog.resolve(c,content(c,r,new CheckOutcomeRule(new DefinitionRef(r.ref().id(),2),
                "Duplicate",Set.of(ABILITY_CHECK),LESS_THAN,Map.of()))));
        var catalog=CheckRuleCatalog.resolve(c,content(c,r)); var rng=new Script();
        reject(()->resolve(rng,subject(other),request(ABILITY_CHECK,10,Optional.of(r.ref())),catalog));
        equal(0,rng.calls);
    }
    public static void malformedRulesAreRejectedAndApprovedDataAreImmutable() {
        reject(()->new CheckOutcomeRule(ref(),"",Set.of(ABILITY_CHECK),AT_LEAST,Map.of()));
        reject(()->new CheckOutcomeRule(ref(),"Empty",Set.of(),AT_LEAST,Map.of()));
        reject(()->rule(AT_LEAST,Map.of(0,SUCCESS)));
        reject(()->rule(AT_LEAST,Map.of(21,FAILURE)));
        var overrides=new HashMap<Integer,CheckOutcomeRule.Outcome>(); overrides.put(20,SUCCESS);
        var kinds=new HashSet<CheckRequest.Kind>(); kinds.add(ABILITY_CHECK);
        var r=new CheckOutcomeRule(ref(),"Snapshot",kinds,AT_LEAST,overrides);
        kinds.clear(); overrides.clear();
        equal(Set.of(ABILITY_CHECK),r.kinds()); equal(Map.of(20,SUCCESS),r.faceOverrides());
        var c=campaign(RuleMode.CUSTOM_DND); var data=new ArrayList<>(List.of(r));
        var approved=new ApprovedCheckRuleContent(c.id(),c.settings().rules(),data);
        data.clear();
        equal(List.of(r),approved.definitions());
    }
    public static void forcedAndVoluntaryFailureOverrideCustomOutcomeAndConsumeNoDice() {
        var c=campaign(RuleMode.CUSTOM_DND); var s=subject(c);
        var r=new CheckOutcomeRule(ref(),"Save rule",Set.of(SAVING_THROW),AT_MOST,Map.of(1,SUCCESS,20,SUCCESS));
        var catalog=CheckRuleCatalog.resolve(c,content(c,r)); var rng=new Script();
        var request=request(SAVING_THROW,99,Optional.of(r.ref()));
        var forced=rng.service().resolve(s,request,Set.of(),List.of(),AUTOMATIC_FAILURE,catalog);
        var voluntary=rng.service().resolve(s,request,Set.of(),List.of(),VOLUNTARY_FAILURE,catalog);
        equal(false,forced.success()); equal(OptionalLong.empty(),forced.total());
        equal(false,voluntary.success()); equal(OptionalLong.empty(),voluntary.total());
        equal(Optional.of(r),forced.outcomeRule()); equal(0,rng.calls);
    }

    public static void main(String[] args) {
        var checks=List.<Runnable>of(CustomCheckRuleChecks::customComparatorIsExplicitAndDoesNotChangeUnselectedDefault,
                CustomCheckRuleChecks::faceOverridesUseSelectedD20AndNotTotalOrDiscardedDie,
                CustomCheckRuleChecks::thresholdComparisonsUseSignedLongTotalsAndInclusiveBoundaries,
                CustomCheckRuleChecks::unapprovedUnknownWrongRevisionAndWrongKindFailBeforeDice,
                CustomCheckRuleChecks::strictCampaignCannotAdmitOrExecuteCustomOutcomeRules,
                CustomCheckRuleChecks::scopesAndDuplicateIdentitiesAreRejected,
                CustomCheckRuleChecks::malformedRulesAreRejectedAndApprovedDataAreImmutable,
                CustomCheckRuleChecks::forcedAndVoluntaryFailureOverrideCustomOutcomeAndConsumeNoDice);
        for(var check:checks) check.run();
        System.out.println("CustomCheckRuleChecks: "+checks.size()+"/"+checks.size()+" passed");
    }
}
