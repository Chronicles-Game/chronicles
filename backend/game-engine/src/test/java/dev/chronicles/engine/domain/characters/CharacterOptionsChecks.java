package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.rules.*;
import java.util.*;

public final class CharacterOptionsChecks {
    private static DefinitionRef ref() { return new DefinitionRef(UUID.randomUUID(), 1); }
    private static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
    private static void reject(Runnable operation) {
        try { operation.run(); } catch (IllegalArgumentException | ArithmeticException expected) { return; }
        throw new AssertionError("Expected rejection");
    }
    public static void resourcesCannotOverspendOrAcceptDuplicateRevision() {
        DefinitionRef rage = ref();
        CharacterResources r = new CharacterResources(List.of(new ResourcePoolSnapshot(rage,3,3)));
        r.spend(rage,2);
        equal(1, r.available(rage));
        reject(() -> r.spend(rage,2)); equal(1, r.available(rage));
        reject(() -> r.spend(rage,-1));
        r.recover(rage,Integer.MAX_VALUE); equal(3, r.available(rage));
        reject(() -> r.add(new ResourcePoolSnapshot(new DefinitionRef(rage.id(),2),3,3)));
        reject(() -> r.add(new ResourcePoolSnapshot(rage,3,3)));
        reject(() -> r.available(ref()));
    }
    public static void resourcesRoundTripWithStableRuntimeCharacter() {
        Campaign campaign = new Campaign(UUID.randomUUID(),"Campaign",
                new CampaignSettings(new RuleSetRef("dnd-2024","5.2.1",RuleMode.STRICT_DND),20,Optional.empty()),GameMode.EXPLORATION);
        PlayerCharacter snapshot = new PlayerCharacter(UUID.randomUUID(),campaign.id(),"Val",
                new AbilityScores(10,10,10,10,10,10),new HitPoints(10,10,0),new CharacterProgression(1,0),
                new Inventory(campaign.id(),List.of()));
        CharacterState state = CharacterState.restore(campaign,snapshot,Optional.empty());
        DefinitionRef ref = ref();
        state.addResource(new ResourcePoolSnapshot(ref,5,3));
        state.spendResource(ref,2);
        CharacterRuntimeSnapshot captured = state.runtimeSnapshot();
        state.recoverResource(ref,4);
        state.applyResolvedDamage(3);
        equal(5, state.resourceAvailable(ref)); equal(7, state.currentHp());
        CharacterState restored = CharacterState.restore(campaign,captured,Optional.empty());
        equal(1,restored.resourceAvailable(ref)); equal(10,restored.currentHp()); equal(state.id(),restored.id());
    }
    public static void choiceOptionsAreFilteredByLevelAbilitiesAndFeatures() {
        DefinitionRef required = ref(), first=ref(), second=ref(), third=ref();
        ChoiceGroup group = new ChoiceGroup(ref(),1,1,List.of(
                new ChoiceOption(first,Prerequisite.none()),
                new ChoiceOption(second,new Prerequisite(3,Map.of(Ability.CHARISMA,13),Set.of(required))),
                new ChoiceOption(third,new Prerequisite(2,Map.of(Ability.STRENGTH,13),Set.of()))));
        AbilityScores scores = new AbilityScores(8,14,15,10,12,18);
        ChoiceContext ctx = new ChoiceContext(3,scores,Set.of(required));
        equal(List.of(first,second),group.eligibleOptions(ctx));
        equal(List.of(first), group.eligibleOptions(new ChoiceContext(1,scores,Set.of())));
        group.validateSelection(ctx,List.of(second));
        reject(() -> group.validateSelection(ctx,List.of(third)));
        reject(() -> group.validateSelection(ctx,List.of(first,second)));
        reject(() -> group.validateSelection(ctx,List.of(first,first)));
        reject(() -> group.validateSelection(ctx,List.of()));
    }
    public static void allRequiredChoiceGroupsMustBeSubmittedAndUnknownGroupsRejected() {
        DefinitionRef a=ref(), b=ref();
        ChoiceGroup g1 = new ChoiceGroup(ref(),1,1,List.of(new ChoiceOption(a,Prerequisite.none())));
        ChoiceGroup g2 = new ChoiceGroup(ref(),0,1,List.of(new ChoiceOption(b,Prerequisite.none())));
        ChoiceContext ctx = new ChoiceContext(1,new AbilityScores(10,10,10,10,10,10),Set.of());
        ChoiceResolver.validate(List.of(g1,g2),ctx,Map.of(g1.ref(),List.of(a)));
        reject(() -> ChoiceResolver.validate(List.of(g1,g2),ctx,Map.of()));
        reject(() -> ChoiceResolver.validate(List.of(g1,g2),ctx,Map.of(g1.ref(),List.of(a),ref(),List.of(b))));
        reject(() -> ChoiceResolver.validate(List.of(g1,g2),ctx,Map.of(g1.ref(),List.of(b))));
    }
    public static void customSkillUsesDynamicDefinitionAndCanUseDifferentAbility() {
        SkillDefinition skill = new SkillDefinition(ref(),"Astral Navigation",Ability.INTELLIGENCE);
        AbilityScores scores = new AbilityScores(8,14,15,16,10,18);
        SkillProficiencies trained = new SkillProficiencies(Map.of(skill.ref(),ProficiencyRank.PROFICIENT));
        equal(6, trained.modifier(skill,scores,3));
        equal(7, trained.modifier(skill,scores,Ability.CHARISMA,3));
        SkillProficiencies untrained = new SkillProficiencies(Map.of());
        equal(3, untrained.modifier(skill,scores,3));
        SkillProficiencies expert = new SkillProficiencies(Map.of(skill.ref(),ProficiencyRank.EXPERTISE));
        equal(9, expert.modifier(skill,scores,3));
    }
    public static void main(String[] args) {
        List<Runnable> checks = List.of(CharacterOptionsChecks::resourcesCannotOverspendOrAcceptDuplicateRevision,
                CharacterOptionsChecks::resourcesRoundTripWithStableRuntimeCharacter,
                CharacterOptionsChecks::choiceOptionsAreFilteredByLevelAbilitiesAndFeatures,
                CharacterOptionsChecks::allRequiredChoiceGroupsMustBeSubmittedAndUnknownGroupsRejected,
                CharacterOptionsChecks::customSkillUsesDynamicDefinitionAndCanUseDifferentAbility);
        for (int i=0;i<checks.size();i++) { checks.get(i).run(); System.out.println("PASS character options check " + (i+1)); }
        System.out.println("CharacterOptionsChecks: " + checks.size() + "/" + checks.size() + " passed");
    }
}
