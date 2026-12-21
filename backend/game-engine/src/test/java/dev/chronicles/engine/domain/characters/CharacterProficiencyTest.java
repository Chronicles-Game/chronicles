package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterProficiencyTest {
    @Test void overlappingSourcesDoNotStack() { CharacterProficiencyChecks.overlappingSourcesDoNotStack(); }
    @Test void expertiseRequiresTrainingAndCannotMultiplyAgain() { CharacterProficiencyChecks.expertiseRequiresTrainingAndCannotMultiplyAgain(); }
    @Test void everyOfficialClassAndBackgroundHasProfile() { CharacterProficiencyChecks.everyOfficialClassAndBackgroundHasProfile(); }
    @Test void multiclassFighterDoesNotReceiveHeavyArmorOrSavingThrows() { CharacterProficiencyChecks.multiclassFighterDoesNotReceiveHeavyArmorOrSavingThrows(); }
    @Test void martialWeaponGroupsAreDistinct() { CharacterProficiencyChecks.martialWeaponGroupsAreDistinct(); }
    @Test void bardRequiresExactMulticlassChoices() { CharacterProficiencyChecks.bardRequiresExactMulticlassChoices(); }
    @Test void approvedCustomGroupsAreDynamic() { CharacterProficiencyChecks.approvedCustomGroupsAreDynamic(); }
    @Test void creationValidatesHumanSkillAndSourceSpecificTraining() { CharacterProficiencyChecks.creationValidatesHumanSkillAndSourceSpecificTraining(); }
    @Test void rogueCreationAndAdvancementRequireExpertiseChoices() { CharacterProficiencyChecks.rogueCreationAndAdvancementRequireExpertiseChoices(); }
    @Test void monkMulticlassCommitsWithoutStartingTraining() { CharacterProficiencyChecks.monkMulticlassCommitsWithoutStartingTraining(); }
    @Test void forgedStartingClassSourceRejectedOnRestore() { CharacterProficiencyChecks.forgedStartingClassSourceRejectedOnRestore(); }
    @Test void customMulticlassUsesApprovedProfileAndAtomicChoices() { CharacterProficiencyChecks.customMulticlassUsesApprovedProfileAndAtomicChoices(); }
}
