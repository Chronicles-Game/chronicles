package dev.chronicles.engine.domain.characters.modifiers;

import org.junit.jupiter.api.Test;

class ModifierSystemTest {
    @Test void independentBonusesAndPenaltiesStackByTarget() { ModifierSystemChecks.independentBonusesAndPenaltiesStackByTarget(); }
    @Test void sameSpellUsesStrongestWholeBundleThenMostRecent() { ModifierSystemChecks.sameSpellUsesStrongestWholeBundleThenMostRecent(); }
    @Test void exclusiveGroupsWorkAcrossExplicitSources() { ModifierSystemChecks.exclusiveGroupsWorkAcrossExplicitSources(); }
    @Test void conditionalFactsAreRequiredAndForbidden() { ModifierSystemChecks.conditionalFactsAreRequiredAndForbidden(); }
    @Test void replacementPrecedenceAndBoundsAreExplicit() { ModifierSystemChecks.replacementPrecedenceAndBoundsAreExplicit(); }
    @Test void d20SourcesCancelAndExtraDiceReachDiceServiceWithoutRerolling() { ModifierSystemChecks.d20SourcesCancelAndExtraDiceReachDiceServiceWithoutRerolling(); }
    @Test void duplicateSpellDiceDoNotStackButDifferentSpellsCan() { ModifierSystemChecks.duplicateSpellDiceDoNotStackButDifferentSpellsCan(); }
    @Test void abilityProjectionFeedsD20WithoutChangingBaseScores() { ModifierSystemChecks.abilityProjectionFeedsD20WithoutChangingBaseScores(); }
    @Test void sourceScopeDuplicateAndKindAreValidated() { ModifierSystemChecks.sourceScopeDuplicateAndKindAreValidated(); }
    @Test void dynamicTargetsAndHomebrewRespectRulesMode() { ModifierSystemChecks.dynamicTargetsAndHomebrewRespectRulesMode(); }
    @Test void resultsAreDeterministicAndInputsAreImmutable() { ModifierSystemChecks.resultsAreDeterministicAndInputsAreImmutable(); }
}
