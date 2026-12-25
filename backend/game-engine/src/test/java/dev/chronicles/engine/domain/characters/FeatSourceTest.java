package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class FeatSourceTest {
    @Test void humanAndOfficialFightingStyleExposeSeparateAuthorizedChoices() { FeatSourceChecks.humanAndOfficialFightingStyleExposeSeparateAuthorizedChoices(); }
    @Test void homebrewSpeciesAndLineageResolveOrderedBenefitsAndRestore() { FeatSourceChecks.homebrewSpeciesAndLineageResolveOrderedBenefitsAndRestore(); }
    @Test void restoreRejectsForgedOriginOwnersAndMissingGrants() { FeatSourceChecks.restoreRejectsForgedOriginOwnersAndMissingGrants(); }
    @Test void customGrantDefinitionsRejectInvalidCategoryAndOrphanTraining() { FeatSourceChecks.customGrantDefinitionsRejectInvalidCategoryAndOrphanTraining(); }
    @Test void customFightingStyleChoiceGrantsCapabilityOnlyFromExplicitSource() { FeatSourceChecks.customFightingStyleChoiceGrantsCapabilityOnlyFromExplicitSource(); }
    @Test void epicBoonLevel19IsAuthorizedButUnimplementedEffectsCannotCommit() { FeatSourceChecks.epicBoonLevel19IsAuthorizedButUnimplementedEffectsCannotCommit(); }
    @Test void restoreCannotBackdateLevelTwoFeatIntoLevelOneOrigin() { FeatSourceChecks.restoreCannotBackdateLevelTwoFeatIntoLevelOneOrigin(); }
}
