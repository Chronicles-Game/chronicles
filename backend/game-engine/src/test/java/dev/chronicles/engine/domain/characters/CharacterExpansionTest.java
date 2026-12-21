package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterExpansionTest {
    @Test void fullOfficialCatalogAddsAllFourSubclassesPerClassAndKeepsSrdIds() { CharacterExpansionChecks.fullOfficialCatalogAddsAllFourSubclassesPerClassAndKeepsSrdIds(); }
    @Test void strictStillRejectsHomebrewAndCustomMayUseFullOfficialCatalog() { CharacterExpansionChecks.strictStillRejectsHomebrewAndCustomMayUseFullOfficialCatalog(); }
    @Test void newBackgroundCanBeSelectedThroughSameCreationRules() { CharacterExpansionChecks.newBackgroundCanBeSelectedThroughSameCreationRules(); }
    @Test void lineagesResolveOnlyForTheirSpeciesAndWoodElfChangesSpeed() { CharacterExpansionChecks.lineagesResolveOnlyForTheirSpeciesAndWoodElfChangesSpeed(); }
    @Test void customLineageUsesExplicitRulesAndRejectsDanglingParent() { CharacterExpansionChecks.customLineageUsesExplicitRulesAndRejectsDanglingParent(); }
    @Test void lineageSpellcastingAbilityMustBeExplicitAndFromAllowedOptions() { CharacterExpansionChecks.lineageSpellcastingAbilityMustBeExplicitAndFromAllowedOptions(); }
}
