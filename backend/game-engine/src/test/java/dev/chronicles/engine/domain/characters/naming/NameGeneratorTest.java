package dev.chronicles.engine.domain.characters.naming;

import org.junit.jupiter.api.Test;

class NameGeneratorTest {
    @Test void allSupportedOfficialSpeciesGetUniqueDefaults() { NameGeneratorChecks.allSupportedOfficialSpeciesGetUniqueDefaults(); }
    @Test void profileOverrideAndNpcGenerationAreIndependentOfSpecies() { NameGeneratorChecks.profileOverrideAndNpcGenerationAreIndependentOfSpecies(); }
    @Test void generationIsSeededAndVaried() { NameGeneratorChecks.generationIsSeededAndVaried(); }
    @Test void customSpeciesCanLinkOrSelectAnyProfile() { NameGeneratorChecks.customSpeciesCanLinkOrSelectAnyProfile(); }
    @Test void cosmeticCustomProfilesAllowedInStrictMode() { NameGeneratorChecks.cosmeticCustomProfilesAllowedInStrictMode(); }
    @Test void malformedProfilesAreRejectedAndCollectionsAreImmutable() { NameGeneratorChecks.malformedProfilesAreRejectedAndCollectionsAreImmutable(); }
}
