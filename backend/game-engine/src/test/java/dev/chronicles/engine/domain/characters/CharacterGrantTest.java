package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterGrantTest {
    @Test void fighterAdvancesAndAcquiresVerifiedUnlocks() { CharacterGrantChecks.fighterAdvancesAndAcquiresVerifiedUnlocks(); }
    @Test void subclassSelectionGrantsOnlySelectedSubclassFeatures() { CharacterGrantChecks.subclassSelectionGrantsOnlySelectedSubclassFeatures(); }
    @Test void abilityIncreaseRecalculatesConstitutionHpForEveryLevel() { CharacterGrantChecks.abilityIncreaseRecalculatesConstitutionHpForEveryLevel(); }
    @Test void recurringAbilityIncreaseHasDistinctMilestonesAndEnforcesCap() { CharacterGrantChecks.recurringAbilityIncreaseHasDistinctMilestonesAndEnforcesCap(); }
    @Test void customChoicesValidatePrerequisitesAndPersistEachOccurrence() { CharacterGrantChecks.customChoicesValidatePrerequisitesAndPersistEachOccurrence(); }
    @Test void changedUnresolvedChoicesAndNewMulticlassRejectWithoutMutation() { CharacterGrantChecks.changedUnresolvedChoicesAndNewMulticlassRejectWithoutMutation(); }
    @Test void unapprovedFeatureIsNotEquivalentToAutomaticUnlock() { CharacterGrantChecks.unapprovedFeatureIsNotEquivalentToAutomaticUnlock(); }
    @Test void restoreRejectsAcquisitionOutsideClassSchedule() { CharacterGrantChecks.restoreRejectsAcquisitionOutsideClassSchedule(); }
    @Test void customAbilityCapAndModifierResourceUseApprovedRule() { CharacterGrantChecks.customAbilityCapAndModifierResourceUseApprovedRule(); }
    @Test void hpOverflowAfterAbilityIncreaseRejectsAllGrants() { CharacterGrantChecks.hpOverflowAfterAbilityIncreaseRejectsAllGrants(); }
    @Test void spellGrowthWithoutNamedMilestoneStillRequiresResolution() { CharacterGrantChecks.spellGrowthWithoutNamedMilestoneStillRequiresResolution(); }
}
