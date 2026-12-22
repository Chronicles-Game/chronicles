package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CustomCheckRuleTest {
    @Test void customComparatorIsExplicitAndDoesNotChangeUnselectedDefault() { CustomCheckRuleChecks.customComparatorIsExplicitAndDoesNotChangeUnselectedDefault(); }
    @Test void faceOverridesUseSelectedD20AndNotTotalOrDiscardedDie() { CustomCheckRuleChecks.faceOverridesUseSelectedD20AndNotTotalOrDiscardedDie(); }
    @Test void thresholdComparisonsUseSignedLongTotalsAndInclusiveBoundaries() { CustomCheckRuleChecks.thresholdComparisonsUseSignedLongTotalsAndInclusiveBoundaries(); }
    @Test void unapprovedUnknownWrongRevisionAndWrongKindFailBeforeDice() { CustomCheckRuleChecks.unapprovedUnknownWrongRevisionAndWrongKindFailBeforeDice(); }
    @Test void strictCampaignCannotAdmitOrExecuteCustomOutcomeRules() { CustomCheckRuleChecks.strictCampaignCannotAdmitOrExecuteCustomOutcomeRules(); }
    @Test void scopesAndDuplicateIdentitiesAreRejected() { CustomCheckRuleChecks.scopesAndDuplicateIdentitiesAreRejected(); }
    @Test void malformedRulesAreRejectedAndApprovedDataAreImmutable() { CustomCheckRuleChecks.malformedRulesAreRejectedAndApprovedDataAreImmutable(); }
    @Test void forcedAndVoluntaryFailureOverrideCustomOutcomeAndConsumeNoDice() { CustomCheckRuleChecks.forcedAndVoluntaryFailureOverrideCustomOutcomeAndConsumeNoDice(); }
}
