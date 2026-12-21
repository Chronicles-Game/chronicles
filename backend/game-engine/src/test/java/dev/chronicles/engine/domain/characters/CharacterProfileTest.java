package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterProfileTest {
    @Test void legacyNameAndConstructorsRemainCompatible() { CharacterProfileChecks.legacyNameAndConstructorsRemainCompatible(); }
    @Test void allFieldsSurviveSaveRestoreInBothModes() { CharacterProfileChecks.allFieldsSurviveSaveRestoreInBothModes(); }
    @Test void updatePreservesIdentityAndMechanicalState() { CharacterProfileChecks.updatePreservesIdentityAndMechanicalState(); }
    @Test void profileSurvivesAllocatedLevelUpAndRestore() { CharacterProfileChecks.profileSurvivesAllocatedLevelUpAndRestore(); }
    @Test void nameGeneratorCanSupplyInitialProfileName() { CharacterProfileChecks.nameGeneratorCanSupplyInitialProfileName(); }
    @Test void invalidProfileDataAndSnapshotMismatchAreRejected() { CharacterProfileChecks.invalidProfileDataAndSnapshotMismatchAreRejected(); }
    @Test void additionalDetailsAreImmutableAndIndependent() { CharacterProfileChecks.additionalDetailsAreImmutableAndIndependent(); }
}
