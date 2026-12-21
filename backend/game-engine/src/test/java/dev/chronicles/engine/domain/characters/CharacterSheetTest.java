package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterSheetTest {
    @Test void originAndCatalogBackedSkillsReflectValidatedCharacter() { CharacterSheetChecks.originAndCatalogBackedSkillsReflectValidatedCharacter(); }
    @Test void liveProjectionsDoNotRefillResourcesOrRetainMutableState() { CharacterSheetChecks.liveProjectionsDoNotRefillResourcesOrRetainMutableState(); }
    @Test void legacyUnallocatedDataDoesNotInventOriginsOrTraining() { CharacterSheetChecks.legacyUnallocatedDataDoesNotInventOriginsOrTraining(); }
    @Test void multiclassCapacityAndActualBalancesRemainSeparate() { CharacterSheetChecks.multiclassCapacityAndActualBalancesRemainSeparate(); }
    @Test void contextualModifiersProjectWithoutRollingOrMutating() { CharacterSheetChecks.contextualModifiersProjectWithoutRollingOrMutating(); }
    @Test void customThresholdsAndCampaignCapUsePinnedRuleSet() { CharacterSheetChecks.customThresholdsAndCampaignCapUsePinnedRuleSet(); }
    @Test void immutableViewsAndReducedSummaryDoNotExposeNarrativeFields() { CharacterSheetChecks.immutableViewsAndReducedSummaryDoNotExposeNarrativeFields(); }
}
