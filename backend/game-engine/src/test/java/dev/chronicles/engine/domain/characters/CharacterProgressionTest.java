package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterProgressionTest {
    @Test void allTwelveClassesHaveCorrectDistinctCapstoneOrFinalSubclassLevel() { CharacterProgressionChecks.allTwelveClassesHaveCorrectDistinctCapstoneOrFinalSubclassLevel(); }
    @Test void allOfficialSubclassSchedulesUseTheirOwnClassMilestones() { CharacterProgressionChecks.allOfficialSubclassSchedulesUseTheirOwnClassMilestones(); }
    @Test void fighterLevelFivePlanUnlocksOnlyThatLevelsFeatures() { CharacterProgressionChecks.fighterLevelFivePlanUnlocksOnlyThatLevelsFeatures(); }
    @Test void multiclassWarlockSubclassGrantsOnlyItsFeatures() { CharacterProgressionChecks.multiclassWarlockSubclassGrantsOnlyItsFeatures(); }
    @Test void repeatedFeatMilestonesAndActionSurgeKeepStableIdentities() { CharacterProgressionChecks.repeatedFeatMilestonesAndActionSurgeKeepStableIdentities(); }
    @Test void featSelectionIsExplicitNotInferredFromCustomName() { CharacterProgressionChecks.featSelectionIsExplicitNotInferredFromCustomName(); }
}
