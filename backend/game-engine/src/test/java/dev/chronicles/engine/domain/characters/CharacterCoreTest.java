package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterCoreTest {
    @Test void hpMutatesOnSameCharacter() { CharacterCoreChecks.hpMutatesOnSameCharacter(); }
    @Test void temporaryHpDoesNotStackAndHealingDoesNotRestoreIt() { CharacterCoreChecks.temporaryHpDoesNotStackAndHealingDoesNotRestoreIt(); }
    @Test void experienceAndEligibilityAreSeparated() { CharacterCoreChecks.experienceAndEligibilityAreSeparated(); }
    @Test void strictProgressionHonorsCapAndOfficialThresholds() { CharacterCoreChecks.strictProgressionHonorsCapAndOfficialThresholds(); }
    @Test void customProgressionResolvesExactRevisionAndAllowsAboveTwenty() { CharacterCoreChecks.customProgressionResolvesExactRevisionAndAllowsAboveTwenty(); }
    @Test void ownershipAndExperienceCannotBeForgedOnRestore() { CharacterCoreChecks.ownershipAndExperienceCannotBeForgedOnRestore(); }
    @Test void standardArrayAndPointBuyValidateAssignments() { CharacterCoreChecks.standardArrayAndPointBuyValidateAssignments(); }
    @Test void rollsUseExistingDiceServiceAndAssignmentCannotInventScores() { CharacterCoreChecks.rollsUseExistingDiceServiceAndAssignmentCannotInventScores(); }
    @Test void modifiersAndProficiencyUseCorrectRoundingAndAbility() { CharacterCoreChecks.modifiersAndProficiencyUseCorrectRoundingAndAbility(); }
}
