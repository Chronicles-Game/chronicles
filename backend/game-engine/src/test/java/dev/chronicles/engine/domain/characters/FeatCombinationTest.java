package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class FeatCombinationTest {
    @Test void compositeFeatAppliesBothBenefitsAtomicallyAndRestores() { FeatCombinationChecks.compositeFeatAppliesBothBenefitsAtomicallyAndRestores(); }
    @Test void compositeCannotUseUnrelatedTrainingProfile() { FeatCombinationChecks.compositeCannotUseUnrelatedTrainingProfile(); }
    @Test void orderedFeatGrantsRespectDependenciesAndRejectForgedOrder() { FeatCombinationChecks.orderedFeatGrantsRespectDependenciesAndRejectForgedOrder(); }
    @Test void grantCategoriesAreAuthoritativeAtAcquisitionAndRestore() { FeatCombinationChecks.grantCategoriesAreAuthoritativeAtAcquisitionAndRestore(); }
    @Test void repeatedSkilledInSameAdvancementRequiresDistinctNewTraining() { FeatCombinationChecks.repeatedSkilledInSameAdvancementRequiresDistinctNewTraining(); }
    @Test void creationRequiresExactOrderAcrossAbilityAndMultipleOriginGrants() { FeatCombinationChecks.creationRequiresExactOrderAcrossAbilityAndMultipleOriginGrants(); }
    @Test void multipleOrdinaryIncreasesRequireExplicitOrderAndRemainAtomic() { FeatCombinationChecks.multipleOrdinaryIncreasesRequireExplicitOrderAndRemainAtomic(); }

    @Test void previewResolvesOrderedPrefixWithoutMutatingCharacter() { FeatCombinationChecks.previewResolvesOrderedPrefixWithoutMutatingCharacter(); }
    @Test void previewRepeatableSkilledExcludesEarlierTraining() { FeatCombinationChecks.previewRepeatableSkilledExcludesEarlierTraining(); }
    @Test void previewTrainingGroupsAreSequentialAndDetectDeadEnds() { FeatCombinationChecks.previewTrainingGroupsAreSequentialAndDetectDeadEnds(); }
    @Test void previewRejectsAllOverCapCustomAbilityOptions() { FeatCombinationChecks.previewRejectsAllOverCapCustomAbilityOptions(); }
}
