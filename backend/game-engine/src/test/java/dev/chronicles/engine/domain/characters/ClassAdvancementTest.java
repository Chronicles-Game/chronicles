package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class ClassAdvancementTest {
    @Test void subclassUnlockUsesClassLevelAndMandatorySelection() { ClassAdvancementChecks.subclassUnlockUsesClassLevelAndMandatorySelection(); }
    @Test void multiclassingRequiresAbilityMinimumsOfExistingAndNewClasses() { ClassAdvancementChecks.multiclassingRequiresAbilityMinimumsOfExistingAndNewClasses(); }
    @Test void totalLevelXpCampaignScopeAndRestoredAllocationAreChecked() { ClassAdvancementChecks.totalLevelXpCampaignScopeAndRestoredAllocationAreChecked(); }
    @Test void customProgressionCanPlanLevelAboveTwentyOnlyWithExplicitClassAndXpRules() { ClassAdvancementChecks.customProgressionCanPlanLevelAboveTwentyOnlyWithExplicitClassAndXpRules(); }
}
