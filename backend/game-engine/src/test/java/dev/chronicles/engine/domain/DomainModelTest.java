package dev.chronicles.engine.domain;

import org.junit.jupiter.api.Test;

class DomainModelTest {
    @Test void definitionVersionIsPositive() { DomainChecks.definitionVersionIsPositive(); }
    @Test void strictRulesLimitLevelAndRejectHomebrewProgression() { DomainChecks.strictRulesLimitLevelAndRejectHomebrewProgression(); }
    @Test void customRulesRequireProgressionReferenceAboveTwenty() { DomainChecks.customRulesRequireProgressionReferenceAboveTwenty(); }
    @Test void hitPointsAreBounded() { DomainChecks.hitPointsAreBounded(); }
    @Test void abilityScoresAndProgressionRejectInvalidValues() { DomainChecks.abilityScoresAndProgressionRejectInvalidValues(); }
    @Test void inventoryPreservesIdentityAndDefensiveCopies() { DomainChecks.inventoryPreservesIdentityAndDefensiveCopies(); }
    @Test void campaignValidatesCharacterOwnershipAndLevelCap() { DomainChecks.campaignValidatesCharacterOwnershipAndLevelCap(); }
    @Test void creatureInstancesHaveIndependentState() { DomainChecks.creatureInstancesHaveIndependentState(); }
    @Test void combatOrderIsImmutableAndValid() { DomainChecks.combatOrderIsImmutableAndValid(); }
    @Test void diceResultsMustMatchDieSides() { DomainChecks.diceResultsMustMatchDieSides(); }
    @Test void magicAndEffectsRetainVersionedDefinitions() { DomainChecks.magicAndEffectsRetainVersionedDefinitions(); }
    @Test void tacticalMapRejectsOutOfBoundsAndCopiesCells() { DomainChecks.tacticalMapRejectsOutOfBoundsAndCopiesCells(); }
    @Test void namesAndVersionsCannotBeBlank() { DomainChecks.namesAndVersionsCannotBeBlank(); }
}
