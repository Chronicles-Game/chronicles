package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CheckSystemAcceptanceTest {
    @Test void realCharacterCheckRetainsAllCalculationComponentsWithoutMutation() { CheckSystemAcceptanceChecks.realCharacterCheckRetainsAllCalculationComponentsWithoutMutation(); }
    @Test void passiveAndActiveUseSameFixedContextAndBreakdown() { CheckSystemAcceptanceChecks.passiveAndActiveUseSameFixedContextAndBreakdown(); }
    @Test void allSixAbilitiesAndSavesUseCorrectDistinctRanks() { CheckSystemAcceptanceChecks.allSixAbilitiesAndSavesUseCorrectDistinctRanks(); }
    @Test void checkResultRejectsMismatchedCalculationEvidence() { CheckSystemAcceptanceChecks.checkResultRejectsMismatchedCalculationEvidence(); }
}
