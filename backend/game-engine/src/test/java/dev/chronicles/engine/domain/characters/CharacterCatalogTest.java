package dev.chronicles.engine.domain.characters;

import org.junit.jupiter.api.Test;

class CharacterCatalogTest {
    @Test void strictLoadsPinnedBuiltInCatalogAndRejectsHomebrew() { CharacterCatalogChecks.strictLoadsPinnedBuiltInCatalogAndRejectsHomebrew(); }
    @Test void customContentIsScopedAndCannotReplaceOfficialIds() { CharacterCatalogChecks.customContentIsScopedAndCannotReplaceOfficialIds(); }
    @Test void customReferencesMustResolveToCorrectTypeAndRevision() { CharacterCatalogChecks.customReferencesMustResolveToCorrectTypeAndRevision(); }
    @Test void subclassDependsOnClassLevelAndParentAndCustomUnlock() { CharacterCatalogChecks.subclassDependsOnClassLevelAndParentAndCustomUnlock(); }
    @Test void provenanceUsesDefinitionIdentityInsteadOfPlayerSuppliedName() { CharacterCatalogChecks.provenanceUsesDefinitionIdentityInsteadOfPlayerSuppliedName(); }
    @Test void inconsistentSubclassSchedulesCannotEnterCatalog() { CharacterCatalogChecks.inconsistentSubclassSchedulesCannotEnterCatalog(); }
}
