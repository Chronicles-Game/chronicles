package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class FeatAcquisitionTest {
    @Test void classMilestoneSelectsActualAsiAndPersistsWithoutReapplying() { FeatAcquisitionChecks.classMilestoneSelectsActualAsiAndPersistsWithoutReapplying(); }
    @Test void unsupportedFeatIsNotAFreeUnlockAndUnqualifiedChoiceFails() { FeatAcquisitionChecks.unsupportedFeatIsNotAFreeUnlockAndUnqualifiedChoiceFails(); }
    @Test void backgroundSkilledGrantsThreeSkillsOrToolsThroughCreation() { FeatAcquisitionChecks.backgroundSkilledGrantsThreeSkillsOrToolsThroughCreation(); }
    @Test void fixedOriginRejectsMissingForgedAndInvalidSelections() { FeatAcquisitionChecks.fixedOriginRejectsMissingForgedAndInvalidSelections(); }
    @Test void skilledCanRepeatWithNewTargetsAtDistinctMilestones() { FeatAcquisitionChecks.skilledCanRepeatWithNewTargetsAtDistinctMilestones(); }
    @Test void restoreRejectsMissingOrExtraFeatProficienciesAndUnownedOrigin() { FeatAcquisitionChecks.restoreRejectsMissingOrExtraFeatProficienciesAndUnownedOrigin(); }
    @Test void homebrewFeatAbilityBenefitAndRepeatPolicyAreAuthoritative() { FeatAcquisitionChecks.homebrewFeatAbilityBenefitAndRepeatPolicyAreAuthoritative(); }
    @Test void previousImplicitAsiSaveStillRestoresAndProjectsFeat() { FeatAcquisitionChecks.previousImplicitAsiSaveStillRestoresAndProjectsFeat(); }
    @Test void strictAsiStopsAtCapWithoutRedistributionOrReduction() { FeatAcquisitionChecks.strictAsiStopsAtCapWithoutRedistributionOrReduction(); }
    @Test void homebrewOfficialAsiIsNotAutomaticallyCappedAtTwenty() { FeatAcquisitionChecks.homebrewOfficialAsiIsNotAutomaticallyCappedAtTwenty(); }
    @Test void customAbilityCapsAreExplicitAndStrictCapsAreRuleSpecific() { FeatAcquisitionChecks.customAbilityCapsAreExplicitAndStrictCapsAreRuleSpecific(); }
    @Test void adaptedModeAliasesPreserveFeatIdentityAndStrictMechanics() { FeatAcquisitionChecks.adaptedModeAliasesPreserveFeatIdentityAndStrictMechanics(); }
    @Test void campaignContentModesAndPinnedPresentationRejectWrongScope() { FeatAcquisitionChecks.campaignContentModesAndPinnedPresentationRejectWrongScope(); }

    @Test void previewUsesProspectiveLevelAndExactScoreResults() { FeatAcquisitionChecks.previewUsesProspectiveLevelAndExactScoreResults(); }
    @Test void previewFixedOriginAndTrainingChoicesUseActualCreationDraft() { FeatAcquisitionChecks.previewFixedOriginAndTrainingChoicesUseActualCreationDraft(); }
    @Test void previewReportsUnresolvedOfficialOriginAndCreationBlockers() { FeatAcquisitionChecks.previewReportsUnresolvedOfficialOriginAndCreationBlockers(); }
}
