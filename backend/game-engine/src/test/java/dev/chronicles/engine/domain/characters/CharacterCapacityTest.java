package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterCapacityTest {
    @Test void allOfficialClassesCoverEveryLevelAndHaveExplicitNumericRows() { CharacterCapacityChecks.allOfficialClassesCoverEveryLevelAndHaveExplicitNumericRows(); }
    @Test void majorMartialResourceAndDieUpgradesAreClassSpecific() { CharacterCapacityChecks.majorMartialResourceAndDieUpgradesAreClassSpecific(); }
    @Test void fullHalfAndPactSpellcastingUseOwnClassTables() { CharacterCapacityChecks.fullHalfAndPactSpellcastingUseOwnClassTables(); }
    @Test void multiclassUsesCeilingForHalfCastersWithoutUnlockingHigherPreparedSpells() { CharacterCapacityChecks.multiclassUsesCeilingForHalfCastersWithoutUnlockingHigherPreparedSpells(); }
    @Test void pactMagicDoesNotIncreaseOrdinaryCasterLevelAndOneCasterKeepsOwnTable() { CharacterCapacityChecks.pactMagicDoesNotIncreaseOrdinaryCasterLevelAndOneCasterKeepsOwnTable(); }
    @Test void thirdCasterUsesOwnTableAloneAndFloorWhenCombined() { CharacterCapacityChecks.thirdCasterUsesOwnTableAloneAndFloorWhenCombined(); }
    @Test void customExplicitClassAndSharedSlotsAboveTwentyAreValidated() { CharacterCapacityChecks.customExplicitClassAndSharedSlotsAboveTwentyAreValidated(); }
    @Test void invalidOrMissingNumericDataCannotPretendToBeComplete() { CharacterCapacityChecks.invalidOrMissingNumericDataCannotPretendToBeComplete(); }
    @Test void subclassNumericDefinitionCannotDeclareAmbiguousCastingOrWrongCoverage() { CharacterCapacityChecks.subclassNumericDefinitionCannotDeclareAmbiguousCastingOrWrongCoverage(); }
    @Test void projectedAdvancementRecalculatesCapacityWithoutChangingCharacterOrAbilityScores() { CharacterCapacityChecks.projectedAdvancementRecalculatesCapacityWithoutChangingCharacterOrAbilityScores(); }
}
