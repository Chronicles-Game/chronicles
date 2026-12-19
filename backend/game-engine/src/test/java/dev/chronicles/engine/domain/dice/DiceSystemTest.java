package dev.chronicles.engine.domain.dice;

import org.junit.jupiter.api.Test;

class DiceSystemTest {
    @Test void normalAndDynamicDice() { DiceSystemChecks.normalAndDynamicDice(); }
    @Test void mixedSignedTermsAndModifiers() { DiceSystemChecks.mixedSignedTermsAndModifiers(); }
    @Test void characterGenerationDropsLowest() { DiceSystemChecks.characterGenerationDropsLowest(); }
    @Test void selectionIsDeterministicForTies() { DiceSystemChecks.selectionIsDeterministicForTies(); }
    @Test void lowestAndExplicitSelection() { DiceSystemChecks.lowestAndExplicitSelection(); }
    @Test void normalD20UsesOneDie() { DiceSystemChecks.normalD20UsesOneDie(); }
    @Test void advantageSelectsHigherAndDoesNotMultiplyModifier() { DiceSystemChecks.advantageSelectsHigherAndDoesNotMultiplyModifier(); }
    @Test void disadvantageSelectsLower() { DiceSystemChecks.disadvantageSelectsLower(); }
    @Test void advantageAndDisadvantageCancel() { DiceSystemChecks.advantageAndDisadvantageCancel(); }
    @Test void rerollReplacesOnlyChosenDieAndReselects() { DiceSystemChecks.rerollReplacesOnlyChosenDieAndReselects(); }
    @Test void multipleRerollsMustUseNewFaces() { DiceSystemChecks.multipleRerollsMustUseNewFaces(); }
    @Test void treatmentDoesNotGenerateNewFace() { DiceSystemChecks.treatmentDoesNotGenerateNewFace(); }
    @Test void replacementDoesNotGenerateNewFace() { DiceSystemChecks.replacementDoesNotGenerateNewFace(); }
    @Test void predeterminedFaceIsNotInventedAsRandomDraw() { DiceSystemChecks.predeterminedFaceIsNotInventedAsRandomDraw(); }
    @Test void appendedDiceAndModifiersDoNotRepeatOriginalRoll() { DiceSystemChecks.appendedDiceAndModifiersDoNotRepeatOriginalRoll(); }
    @Test void independentWholeRollsRemainAvailable() { DiceSystemChecks.independentWholeRollsRemainAvailable(); }
    @Test void invalidInputFailsBeforeRng() { DiceSystemChecks.invalidInputFailsBeforeRng(); }
    @Test void adjustmentAndDrawLimitsAreCumulative() { DiceSystemChecks.adjustmentAndDrawLimitsAreCumulative(); }
    @Test void invalidAdjustmentsAreRejectedAtomically() { DiceSystemChecks.invalidAdjustmentsAreRejectedAtomically(); }
    @Test void generatorOutOfRangeIsRejected() { DiceSystemChecks.generatorOutOfRangeIsRejected(); }
    @Test void resultAndExpressionAreImmutable() { DiceSystemChecks.resultAndExpressionAreImmutable(); }
    @Test void totalIsNotLimitedToIntAndCanBeNegative() { DiceSystemChecks.totalIsNotLimitedToIntAndCanBeNegative(); }
    @Test void secureRandomProducesValidFaces() { DiceSystemChecks.secureRandomProducesValidFaces(); }
}
