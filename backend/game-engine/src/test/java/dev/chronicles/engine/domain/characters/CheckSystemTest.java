package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CheckSystemTest {
    @Test void plainChecksMeetDcAndNaturalFacesDoNotOverrideTotals() { CheckSystemChecks.plainChecksMeetDcAndNaturalFacesDoNotOverrideTotals(); }
    @Test void characterUsesPinnedCustomSkillAndAlternativeAbilityWithoutChangingState() { CheckSystemChecks.characterUsesPinnedCustomSkillAndAlternativeAbilityWithoutChangingState(); }
    @Test void creatureExpertiseAndToolSkillAdvantageNeverDoubleCountProficiency() { CheckSystemChecks.creatureExpertiseAndToolSkillAdvantageNeverDoubleCountProficiency(); }
    @Test void sourcesCancelAndExtraDiceAndEffectiveAbilityAreAppliedOnce() { CheckSystemChecks.sourcesCancelAndExtraDiceAndEffectiveAbilityAreAppliedOnce(); }
    @Test void savesUseSeparateProficiencyAndTargets() { CheckSystemChecks.savesUseSeparateProficiencyAndTargets(); }
    @Test void forcedAndVoluntaryFailureDoNotDrawDice() { CheckSystemChecks.forcedAndVoluntaryFailureDoNotDrawDice(); }
    @Test void passivePerceptionUsesFixedContextWithoutDrawingDice() { CheckSystemChecks.passivePerceptionUsesFixedContextWithoutDrawingDice(); }
    @Test void wrongScopeAndUnknownRevisionFailBeforeRandomness() { CheckSystemChecks.wrongScopeAndUnknownRevisionFailBeforeRandomness(); }
    @Test void toolAdvantageCancelsDisadvantageAndHalfRankDoesNotQualify() { CheckSystemChecks.toolAdvantageCancelsDisadvantageAndHalfRankDoesNotQualify(); }
    @Test void halfProficiencyRoundsDownAndContextFactsGateModifiers() { CheckSystemChecks.halfProficiencyRoundsDownAndContextFactsGateModifiers(); }
    @Test void legacyUnknownTrainingFailsClosedAndDoesNotInventSkillRanks() { CheckSystemChecks.legacyUnknownTrainingFailsClosedAndDoesNotInventSkillRanks(); }
    @Test void catalogAndCreatureScopeAndToolTypeAreChecked() { CheckSystemChecks.catalogAndCreatureScopeAndToolTypeAreChecked(); }
}
