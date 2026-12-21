package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.dice.*;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.rules.*;
import java.util.*;

public final class CharacterCoreChecks {
    private static final RuleSetRef STRICT = new RuleSetRef("dnd-2024", "5.2.1", RuleMode.STRICT_DND);
    private static final RuleSetRef CUSTOM = new RuleSetRef("custom", "1", RuleMode.CUSTOM_DND);
    private static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
    private static void reject(Runnable operation) {
        try { operation.run(); } catch (IllegalArgumentException | ArithmeticException expected) { return; }
        throw new AssertionError("Expected rejection");
    }
    private static Campaign campaign(RuleSetRef rules, int cap, Optional<DefinitionRef> custom) {
        return new Campaign(UUID.randomUUID(), "Test", new CampaignSettings(rules, cap, custom), GameMode.EXPLORATION);
    }
    private static PlayerCharacter snapshot(Campaign campaign, int level, long xp, HitPoints hp) {
        return new PlayerCharacter(UUID.randomUUID(), campaign.id(), "Val", new AbilityScores(8, 14, 15, 10, 12, 18),
                hp, new CharacterProgression(level, xp), new Inventory(campaign.id(), List.of()));
    }
    public static void hpMutatesOnSameCharacter() {
        Campaign c = campaign(STRICT, 20, Optional.empty());
        PlayerCharacter before = snapshot(c, 1, 0, new HitPoints(24, 24, 5));
        CharacterState state = CharacterState.restore(c, before, Optional.empty());
        UUID id = state.id();
        state.applyResolvedDamage(8);
        equal(21, state.currentHp()); equal(0, state.temporaryHp());
        state.applyResolvedDamage(3); state.applyResolvedDamage(4);
        equal(14, state.currentHp());
        state.heal(20); equal(24, state.currentHp()); equal(id, state.id());
        equal(new HitPoints(24, 24, 5), before.hitPoints());
        equal(new HitPoints(24, 24, 0), state.snapshot().hitPoints());
    }
    public static void temporaryHpDoesNotStackAndHealingDoesNotRestoreIt() {
        Campaign c = campaign(STRICT, 20, Optional.empty());
        CharacterState state = CharacterState.restore(c, snapshot(c, 1, 0, new HitPoints(24, 10, 5)), Optional.empty());
        state.receiveTemporaryHp(3, false); equal(5, state.temporaryHp());
        state.receiveTemporaryHp(3, true); equal(3, state.temporaryHp());
        state.receiveTemporaryHp(8, true); equal(8, state.temporaryHp());
        state.heal(5); equal(15, state.currentHp()); equal(8, state.temporaryHp());
        state.applyResolvedDamage(100); equal(0, state.currentHp()); equal(0, state.temporaryHp());
        reject(() -> state.applyResolvedDamage(-1)); reject(() -> state.heal(-1)); reject(() -> state.receiveTemporaryHp(-1, true));
        equal(0, state.currentHp());
    }
    public static void experienceAndEligibilityAreSeparated() {
        Campaign c = campaign(STRICT, 20, Optional.empty());
        CharacterState state = CharacterState.restore(c, snapshot(c, 1, 299, new HitPoints(12, 12, 0)), Optional.empty());
        equal(false, state.isNextLevelEligible());
        state.awardExperience(1);
        equal(true, state.isNextLevelEligible()); equal(1, state.level()); equal(300L, state.experiencePoints());
        reject(() -> state.awardExperience(-1));
        equal(300L, state.experiencePoints());
    }
    public static void strictProgressionHonorsCapAndOfficialThresholds() {
        Campaign c = campaign(STRICT, 20, Optional.empty());
        ProgressionRules p = ProgressionRules.resolve(c.settings(), Optional.empty());
        equal(300L, p.xpForLevel(2)); equal(355000L, p.xpForLevel(20));
        equal(2, p.proficiencyBonus(1)); equal(3, p.proficiencyBonus(5)); equal(6, p.proficiencyBonus(20));
        reject(() -> p.xpForLevel(21));
        Campaign limited = campaign(STRICT, 3, Optional.empty());
        CharacterState state = CharacterState.restore(limited, snapshot(limited, 3, 99999, new HitPoints(10,10,0)), Optional.empty());
        equal(false, state.isNextLevelEligible());
    }
    public static void customProgressionResolvesExactRevisionAndAllowsAboveTwenty() {
        DefinitionRef ref = new DefinitionRef(UUID.randomUUID(), 2);
        Campaign c = campaign(CUSTOM, 22, Optional.of(ref));
        List<ProgressionStep> steps = new ArrayList<>();
        for (int level=1; level<=22; level++) steps.add(new ProgressionStep(level, (level-1)*1000L, level));
        CustomProgression custom = new CustomProgression(ref, steps);
        ProgressionRules p = ProgressionRules.resolve(c.settings(), Optional.of(custom));
        equal(21000L, p.xpForLevel(22)); equal(22, p.proficiencyBonus(22));
        CharacterState state = CharacterState.restore(c, snapshot(c, 21, 21000, new HitPoints(10,10,0)), Optional.of(custom));
        equal(true, state.isNextLevelEligible()); equal(21, state.level());
        reject(() -> ProgressionRules.resolve(c.settings(), Optional.empty()));
        reject(() -> ProgressionRules.resolve(c.settings(), Optional.of(new CustomProgression(new DefinitionRef(ref.id(),1),steps))));
        reject(() -> new CustomProgression(ref, List.of(new ProgressionStep(1,0,2),new ProgressionStep(3,100,2))));
        reject(() -> new CustomProgression(ref, List.of(new ProgressionStep(1,0,2),new ProgressionStep(2,0,2))));
        reject(() -> ProgressionRules.resolve(c.settings(),Optional.of(new CustomProgression(ref,steps.subList(0,20)))));
        Campaign strict = campaign(STRICT,20,Optional.empty());
        reject(() -> ProgressionRules.resolve(strict.settings(), Optional.of(custom)));
    }
    public static void ownershipAndExperienceCannotBeForgedOnRestore() {
        Campaign c = campaign(STRICT,20,Optional.empty());
        Campaign foreign = campaign(STRICT,20,Optional.empty());
        reject(() -> CharacterState.restore(c, snapshot(foreign,1,0,new HitPoints(10,10,0)),Optional.empty()));
        reject(() -> CharacterState.restore(c, snapshot(c,2,299,new HitPoints(10,10,0)),Optional.empty()));
    }
    public static void standardArrayAndPointBuyValidateAssignments() {
        AbilityGeneration.validateStandardArray(new AbilityScores(8,15,14,13,12,10));
        reject(() -> AbilityGeneration.validateStandardArray(new AbilityScores(8,15,15,13,12,10)));
        equal(27, AbilityGeneration.pointBuyCost(new AbilityScores(15,15,15,8,8,8)));
        reject(() -> AbilityGeneration.pointBuyCost(new AbilityScores(15,15,15,9,8,8)));
        reject(() -> AbilityGeneration.pointBuyCost(new AbilityScores(16,10,10,10,10,10)));
    }
    public static void rollsUseExistingDiceServiceAndAssignmentCannotInventScores() {
        int[] faces = {6,5,4,1, 1,1,1,1, 6,6,6,6, 2,3,4,5, 2,2,2,2, 4,4,4,4};
        int[] cursor = {0};
        DiceService dice = new DiceService(sides -> faces[cursor[0]++]);
        List<RollResult> rolls = AbilityGeneration.rollScores(dice);
        equal(24, cursor[0]); equal(List.of(15L,3L,18L,12L,6L,12L), rolls.stream().map(RollResult::total).toList());
        AbilityGeneration.validateRolledAssignment(new AbilityScores(18,12,15,3,6,12), rolls);
        reject(() -> AbilityGeneration.validateRolledAssignment(new AbilityScores(18,12,15,3,6,13), rolls));
        // A structurally valid DiceRoll with no genuine draw must not be admitted as rolled scores.
        List<RollResult> altered = new ArrayList<>(rolls);
        RollResult original = altered.getFirst();
        List<DieResult> invented = original.dice().stream()
                .map(die -> new DieResult(die.ref(),die.sides(),List.of(),die.effectiveFace())).toList();
        altered.set(0,new RollResult(original.expression(),invented,List.of()));
        reject(() -> AbilityGeneration.validateRolledAssignment(new AbilityScores(18,12,15,3,6,12),altered));

    }
    public static void modifiersAndProficiencyUseCorrectRoundingAndAbility() {
        AbilityScores scores = new AbilityScores(9,14,15,10,12,18);
        equal(-1, CharacterStatistics.abilityModifier(scores, Ability.STRENGTH));
        equal(2, CharacterStatistics.abilityModifier(scores, Ability.CONSTITUTION));
        equal(4, CharacterStatistics.abilityModifier(scores, Ability.CHARISMA));
        equal(1, CharacterStatistics.testModifier(scores, Ability.STRENGTH, 5, ProficiencyRank.HALF));
        equal(8, CharacterStatistics.testModifier(scores, Ability.DEXTERITY, 3, ProficiencyRank.EXPERTISE));
        equal(13, CharacterStatistics.passivePerception(scores, 2, ProficiencyRank.PROFICIENT));
    }
    public static void main(String[] args) {
        List<Runnable> checks = List.of(
                CharacterCoreChecks::hpMutatesOnSameCharacter,
                CharacterCoreChecks::temporaryHpDoesNotStackAndHealingDoesNotRestoreIt,
                CharacterCoreChecks::experienceAndEligibilityAreSeparated,
                CharacterCoreChecks::strictProgressionHonorsCapAndOfficialThresholds,
                CharacterCoreChecks::customProgressionResolvesExactRevisionAndAllowsAboveTwenty,
                CharacterCoreChecks::ownershipAndExperienceCannotBeForgedOnRestore,
                CharacterCoreChecks::standardArrayAndPointBuyValidateAssignments,
                CharacterCoreChecks::rollsUseExistingDiceServiceAndAssignmentCannotInventScores,
                CharacterCoreChecks::modifiersAndProficiencyUseCorrectRoundingAndAbility);
        for (int i=0; i<checks.size(); i++) { checks.get(i).run(); System.out.println("PASS character core check " + (i+1)); }
        System.out.println("CharacterCoreChecks: " + checks.size() + "/" + checks.size() + " passed");
    }
}
