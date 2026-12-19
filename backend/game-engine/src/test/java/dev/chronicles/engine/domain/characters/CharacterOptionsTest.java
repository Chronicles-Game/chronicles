package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterOptionsTest {
    @Test void resourcesCannotOverspendOrAcceptDuplicateRevision() { CharacterOptionsChecks.resourcesCannotOverspendOrAcceptDuplicateRevision(); }
    @Test void resourcesRoundTripWithStableRuntimeCharacter() { CharacterOptionsChecks.resourcesRoundTripWithStableRuntimeCharacter(); }
    @Test void choiceOptionsAreFilteredByLevelAbilitiesAndFeatures() { CharacterOptionsChecks.choiceOptionsAreFilteredByLevelAbilitiesAndFeatures(); }
    @Test void allRequiredChoiceGroupsMustBeSubmittedAndUnknownGroupsRejected() { CharacterOptionsChecks.allRequiredChoiceGroupsMustBeSubmittedAndUnknownGroupsRejected(); }
    @Test void customSkillUsesDynamicDefinitionAndCanUseDifferentAbility() { CharacterOptionsChecks.customSkillUsesDynamicDefinitionAndCanUseDifferentAbility(); }
}
