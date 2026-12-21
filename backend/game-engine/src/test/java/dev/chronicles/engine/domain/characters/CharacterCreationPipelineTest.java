package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterCreationPipelineTest {
    @Test void completeApprovedCustomCreationInitializesOnlyValidatedValues() { CharacterCreationPipelineChecks.completeApprovedCustomCreationInitializesOnlyValidatedValues(); }
    @Test void originSurvivesLevelUpAndProfileUpdates() { CharacterCreationPipelineChecks.originSurvivesLevelUpAndProfileUpdates(); }
    @Test void standardOriginsHaveMandatoryBlockersInBothRulesModes() { CharacterCreationPipelineChecks.standardOriginsHaveMandatoryBlockersInBothRulesModes(); }
    @Test void emptyLoadoutMustBeExplicitCustomCatalogContent() { CharacterCreationPipelineChecks.emptyLoadoutMustBeExplicitCustomCatalogContent(); }
    @Test void mandatorySelectionsCannotBeOmittedOrForged() { CharacterCreationPipelineChecks.mandatorySelectionsCannotBeOmittedOrForged(); }
    @Test void finalizationRevalidatesPointBuyAndTrustedRolls() { CharacterCreationPipelineChecks.finalizationRevalidatesPointBuyAndTrustedRolls(); }
    @Test void savedOriginChecksStartingAllocationAndGrants() { CharacterCreationPipelineChecks.savedOriginChecksStartingAllocationAndGrants(); }
    @Test void customResourceBalancesMustBeExplicitAndWithinCapacity() { CharacterCreationPipelineChecks.customResourceBalancesMustBeExplicitAndWithinCapacity(); }
    @Test void approvedLevelOneSubclassGrantsArePersisted() { CharacterCreationPipelineChecks.approvedLevelOneSubclassGrantsArePersisted(); }
    @Test void unresolvedCustomOriginFeatureAndSpellChoicesBlockCreation() { CharacterCreationPipelineChecks.unresolvedCustomOriginFeatureAndSpellChoicesBlockCreation(); }
}
