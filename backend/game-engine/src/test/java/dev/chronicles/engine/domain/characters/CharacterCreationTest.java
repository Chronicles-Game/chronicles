package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterCreationTest {
    @Test void strictCreationCalculatesBackgroundBonusesAndBaseStatistics() { CharacterCreationChecks.strictCreationCalculatesBackgroundBonusesAndBaseStatistics(); }
    @Test void strictCreationRejectsInventedBonusesSkillsAndLanguages() { CharacterCreationChecks.strictCreationRejectsInventedBonusesSkillsAndLanguages(); }
    @Test void previewRejectsWrongCampaignAndInvalidArrayAndEarlySubclass() { CharacterCreationChecks.previewRejectsWrongCampaignAndInvalidArrayAndEarlySubclass(); }
    @Test void approvedCustomClassSpeciesBackgroundSkillAndLanguageUseSameEngine() { CharacterCreationChecks.approvedCustomClassSpeciesBackgroundSkillAndLanguageUseSameEngine(); }
    @Test void pointBuyAndRolledCreationUseExistingGenerationRules() { CharacterCreationChecks.pointBuyAndRolledCreationUseExistingGenerationRules(); }
    @Test void customSubclassChoiceAndPinnedProgressionAreValidated() { CharacterCreationChecks.customSubclassChoiceAndPinnedProgressionAreValidated(); }
}
