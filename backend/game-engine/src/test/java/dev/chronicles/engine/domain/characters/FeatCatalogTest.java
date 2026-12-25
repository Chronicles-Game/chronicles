package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class FeatCatalogTest {
    @Test void srdContainsUnrepresentedFeatIdentities() { FeatCatalogChecks.srdContainsUnrepresentedFeatIdentities(); }
    @Test void srdFourCategoriesAndStableOriginIds() { FeatCatalogChecks.srdFourCategoriesAndStableOriginIds(); }
    @Test void levelAndAbilityAlternativesAreIndependent() { FeatCatalogChecks.levelAndAbilityAlternativesAreIndependent(); }
    @Test void requiresActualCapabilityNotNameOrClassLevel() { FeatCatalogChecks.requiresActualCapabilityNotNameOrClassLevel(); }
    @Test void repeatabilityUsesStableIdentityAndVariant() { FeatCatalogChecks.repeatabilityUsesStableIdentityAndVariant(); }
    @Test void approvedCustomRequirementsUseClassTrainingAndOwnedFeat() { FeatCatalogChecks.approvedCustomRequirementsUseClassTrainingAndOwnedFeat(); }
    @Test void malformedReferencesAndDuplicateVariantsFailClosed() { FeatCatalogChecks.malformedReferencesAndDuplicateVariantsFailClosed(); }
    @Test void realCharacterPreviewIsReadOnlyAndUsesCurrentState() { FeatCatalogChecks.realCharacterPreviewIsReadOnlyAndUsesCurrentState(); }
    @Test void officialVariantFamilyCannotBeExtendedByCustomAlias() { FeatCatalogChecks.officialVariantFamilyCannotBeExtendedByCustomAlias(); }
    @Test void prerequisiteDataCannotBeMutatedAndRejectsInvalidTypes() { FeatCatalogChecks.prerequisiteDataCannotBeMutatedAndRejectsInvalidTypes(); }
}
