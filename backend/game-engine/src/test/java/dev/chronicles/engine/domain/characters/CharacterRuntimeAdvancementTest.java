package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterRuntimeAdvancementTest {
    @Test void rankIsSparseAndIndependentOfCharacterLevel() { CharacterRuntimeAdvancementChecks.rankIsSparseAndIndependentOfCharacterLevel(); }
    @Test void customRankCapCoversOrdinaryPactAndSharedTables() { CharacterRuntimeAdvancementChecks.customRankCapCoversOrdinaryPactAndSharedTables(); }
    @Test void lowerCustomCapRejectsUnsupportedOfficialRowsWithoutTruncation() { CharacterRuntimeAdvancementChecks.lowerCustomCapRejectsUnsupportedOfficialRowsWithoutTruncation(); }
    @Test void numericAdvanceUpdatesSameStateAndPreservesSpentResources() { CharacterRuntimeAdvancementChecks.numericAdvanceUpdatesSameStateAndPreservesSpentResources(); }
    @Test void missingChoicesAndXpAndOverflowDoNotMutateState() { CharacterRuntimeAdvancementChecks.missingChoicesAndXpAndOverflowDoNotMutateState(); }
    @Test void officialMilestonesAndUnapprovedNumericRowsFailClosed() { CharacterRuntimeAdvancementChecks.officialMilestonesAndUnapprovedNumericRowsFailClosed(); }
    @Test void restoreRequiresCatalogAndMatchingAllocationAndResources() { CharacterRuntimeAdvancementChecks.restoreRequiresCatalogAndMatchingAllocationAndResources(); }
    @Test void ordinarySlotsAreIndependentAndNewRankDoesNotRefillOldSlots() { CharacterRuntimeAdvancementChecks.ordinarySlotsAreIndependentAndNewRankDoesNotRefillOldSlots(); }
    @Test void conflictsAndReducedPoolsRejectBeforeCommit() { CharacterRuntimeAdvancementChecks.conflictsAndReducedPoolsRejectBeforeCommit(); }
    @Test void customFeatureMilestonesCannotBeSkippedEvenWithNumericApproval() { CharacterRuntimeAdvancementChecks.customFeatureMilestonesCannotBeSkippedEvenWithNumericApproval(); }
    @Test void levelUpPreservesHpRatioRoundedToNearestInteger() { CharacterRuntimeAdvancementChecks.levelUpPreservesHpRatioRoundedToNearestInteger(); }
}
