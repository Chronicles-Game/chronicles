package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterSystemAcceptanceTest {
    @Test void approvedCustomLifecycleSurvivesSnapshotAndRestore() { CharacterSystemAcceptanceChecks.approvedCustomLifecycleSurvivesSnapshotAndRestore(); }
    @Test void officialClassPreviewsAndMandatoryBlockersAcrossProfilesAndModes() { CharacterSystemAcceptanceChecks.officialClassPreviewsAndMandatoryBlockersAcrossProfilesAndModes(); }
    @Test void rejectedCommandsLeaveProjectionAndAuthoritativeSnapshotUnchanged() { CharacterSystemAcceptanceChecks.rejectedCommandsLeaveProjectionAndAuthoritativeSnapshotUnchanged(); }
    @Test void restoreRejectsWrongCatalogScopeRevisionAndCapacityWithoutChangingOriginal() { CharacterSystemAcceptanceChecks.restoreRejectsWrongCatalogScopeRevisionAndCapacityWithoutChangingOriginal(); }
}
