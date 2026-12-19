package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.rules.*;
import java.util.*;

public final class CharacterCatalogChecks {
    static DefinitionRef ref() { return new DefinitionRef(UUID.randomUUID(), 1); }
    static Campaign campaign(RuleMode mode) {
        return new Campaign(UUID.randomUUID(), "Campaign", new CampaignSettings(
                new RuleSetRef("dnd-2024", "5.2.1", mode), 20, Optional.empty()), GameMode.EXPLORATION);
    }
    static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
    static void reject(Runnable operation) {
        try { operation.run(); } catch (IllegalArgumentException | ArithmeticException expected) { return; }
        throw new AssertionError("Expected rejection");
    }
    static <T extends CharacterDefinition> T named(CharacterCatalog catalog, Class<T> type, String name) {
        return catalog.definitions(type).stream().filter(d -> d.name().equals(name)).findFirst().orElseThrow();
    }
    static CharacterCatalog baseline(Campaign campaign) {
        return CharacterCatalog.resolve(campaign, Optional.empty());
    }
    static ApprovedCharacterContent approved(Campaign campaign, CharacterDefinition... definitions) {
        return new ApprovedCharacterContent(campaign.id(), campaign.settings().rules(), List.of(definitions));
    }
    public static void strictLoadsPinnedBuiltInCatalogAndRejectsHomebrew() {
        Campaign strict = campaign(RuleMode.STRICT_DND);
        CharacterCatalog catalog = baseline(strict);
        equal(12, catalog.definitions(ClassDefinition.class).size());
        equal(12, catalog.definitions(SubclassDefinition.class).size());
        equal(9, catalog.definitions(SpeciesDefinition.class).size());
        equal(4, catalog.definitions(BackgroundDefinition.class).size());
        equal(18, catalog.definitions(SkillDefinition.class).size());
        equal(19, catalog.definitions(LanguageDefinition.class).size());
        equal(10, named(catalog, ClassDefinition.class, "Fighter").hitDieSides());
        equal(6, named(catalog, ClassDefinition.class, "Wizard").hitDieSides());
        equal(12, named(catalog, ClassDefinition.class, "Barbarian").hitDieSides());
        reject(() -> CharacterCatalog.resolve(strict, Optional.of(
                approved(strict, new LanguageDefinition(ref(), "Moon Speech", true)))));
        equal(named(catalog, ClassDefinition.class, "Fighter").ref(),
                named(baseline(strict), ClassDefinition.class, "Fighter").ref());
    }
    public static void customContentIsScopedAndCannotReplaceOfficialIds() {
        Campaign custom = campaign(RuleMode.CUSTOM_DND);
        LanguageDefinition moon = new LanguageDefinition(ref(), "Moon Speech", true);
        ApprovedCharacterContent bundle = approved(custom, moon);
        CharacterCatalog catalog = CharacterCatalog.resolve(custom, Optional.of(bundle));
        equal(moon, catalog.require(moon.ref(), LanguageDefinition.class));
        reject(() -> baseline(custom).require(moon.ref(), LanguageDefinition.class));
        reject(() -> CharacterCatalog.resolve(campaign(RuleMode.CUSTOM_DND), Optional.of(bundle)));
        Campaign changed = new Campaign(custom.id(), custom.name(), new CampaignSettings(
                new RuleSetRef("dnd-2024", "changed", RuleMode.CUSTOM_DND),20,Optional.empty()), custom.mode());
        reject(() -> CharacterCatalog.resolve(changed, Optional.of(bundle)));
        LanguageDefinition common = named(catalog, LanguageDefinition.class, "Common");
        LanguageDefinition impostor = new LanguageDefinition(new DefinitionRef(common.ref().id(), 2),"Other Common",true);
        reject(() -> CharacterCatalog.resolve(custom, Optional.of(approved(custom, impostor))));
        reject(() -> CharacterCatalog.resolve(custom, Optional.of(approved(custom, moon, moon))));
        reject(() -> catalog.require(new DefinitionRef(moon.ref().id(), 2), LanguageDefinition.class));
        reject(() -> catalog.require(moon.ref(), ClassDefinition.class));
    }
    public static void customReferencesMustResolveToCorrectTypeAndRevision() {
        Campaign c = campaign(RuleMode.CUSTOM_DND);
        CharacterCatalog base = baseline(c);
        DefinitionRef stealth = named(base,SkillDefinition.class,"Stealth").ref();
        DefinitionRef common = named(base,LanguageDefinition.class,"Common").ref();
        BackgroundDefinition wrong = new BackgroundDefinition(ref(),"Invalid",
                Set.of(Ability.DEXTERITY),List.of(List.of(1)),20,Set.of(common),Set.of());
        reject(() -> CharacterCatalog.resolve(c, Optional.of(approved(c,wrong))));
        BackgroundDefinition stale = new BackgroundDefinition(ref(),"Stale",
                Set.of(Ability.DEXTERITY),List.of(List.of(1)),20,
                Set.of(new DefinitionRef(stealth.id(),2)),Set.of());
        reject(() -> CharacterCatalog.resolve(c, Optional.of(approved(c,stale))));
        FeatureDefinition wrongKind = new FeatureDefinition(ref(),"Not a feat",FeatureKind.CLASS_FEATURE);
        BackgroundDefinition wrongFeature = new BackgroundDefinition(ref(),"Invalid feat",
                Set.of(Ability.DEXTERITY),List.of(List.of(1)),20,Set.of(stealth),Set.of(wrongKind.ref()));
        reject(() -> CharacterCatalog.resolve(c, Optional.of(approved(c,wrongFeature,wrongKind))));
        SubclassDefinition orphan = new SubclassDefinition(ref(),"Orphan",ref(),Map.of());
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,orphan))));
        reject(() -> new BackgroundDefinition(ref(),"Invalid pattern",Set.of(Ability.DEXTERITY),
                List.of(List.of(1,1)),20,Set.of(),Set.of()));
    }
    public static void subclassDependsOnClassLevelAndParentAndCustomUnlock() {
        Campaign c = campaign(RuleMode.CUSTOM_DND);
        CharacterCatalog base = baseline(c);
        ClassDefinition fighter = named(base,ClassDefinition.class,"Fighter");
        equal(0, base.eligibleSubclasses(fighter.ref(),2).size());
        equal("Champion",base.eligibleSubclasses(fighter.ref(),3).getFirst().name());
        ClassDefinition astral = new ClassDefinition(ref(),"Astral Knight",14,30,1,
                List.of(Map.of(Ability.INTELLIGENCE,14)),Set.of(Ability.INTELLIGENCE),
                0,Set.of(),Map.of());
        SubclassDefinition star = new SubclassDefinition(ref(),"Star Guardian",astral.ref(),Map.of());
        CharacterCatalog catalog = CharacterCatalog.resolve(c,Optional.of(approved(c,astral,star)));
        equal(List.of(star), catalog.eligibleSubclasses(astral.ref(),1));
        reject(() -> catalog.validateSubclass(fighter.ref(),3,star.ref()));
        reject(() -> catalog.validateSubclass(fighter.ref(),2,named(base,SubclassDefinition.class,"Champion").ref()));
        equal(true, fighter.meetsMulticlassAbilityRequirement(new AbilityScores(8,13,10,10,10,10)));
        equal(false, fighter.meetsMulticlassAbilityRequirement(new AbilityScores(12,12,10,10,10,10)));
        equal(false, astral.meetsMulticlassAbilityRequirement(new AbilityScores(18,18,18,13,18,18)));
    }
    public static void provenanceUsesDefinitionIdentityInsteadOfPlayerSuppliedName() {
        Campaign c = campaign(RuleMode.CUSTOM_DND);
        CharacterCatalog base = baseline(c);
        LanguageDefinition official = named(base,LanguageDefinition.class,"Common");
        LanguageDefinition imitation = new LanguageDefinition(ref(),"Common",true);
        CharacterCatalog catalog = CharacterCatalog.resolve(c,Optional.of(approved(c,imitation)));
        equal(CharacterCatalog.Source.SRD_5_2_1,catalog.sourceOf(official.ref()));
        equal(CharacterCatalog.Source.CAMPAIGN_CUSTOM,catalog.sourceOf(imitation.ref()));
        reject(() -> catalog.sourceOf(new DefinitionRef(imitation.ref().id(),2)));
    }
    public static void inconsistentSubclassSchedulesCannotEnterCatalog() {
        Campaign c = campaign(RuleMode.CUSTOM_DND);
        DefinitionRef classRef = ref();
        ClassDefinition p = new ClassDefinition(classRef,"Custom",8,5,2,
                List.of(Map.of()),Set.of(),0,Set.of(),Map.of());
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,p))));
        FeatureDefinition feature = new FeatureDefinition(ref(),"Special",FeatureKind.SUBCLASS_FEATURE);
        SubclassDefinition tooEarly = new SubclassDefinition(ref(),"Early",classRef,Map.of(1,Set.of(feature.ref())));
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,p,feature,tooEarly))));
        SubclassDefinition tooLate = new SubclassDefinition(ref(),"Late",classRef,Map.of(6,Set.of(feature.ref())));
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,p,feature,tooLate))));
        SubclassDefinition valid = new SubclassDefinition(ref(),"Valid",classRef,Map.of(2,Set.of(feature.ref())));
        CharacterCatalog catalog = CharacterCatalog.resolve(c,Optional.of(approved(c,p,feature,valid)));
        equal(List.of(valid),catalog.eligibleSubclasses(classRef,2));
    }
    public static void main(String[] args) {
        List<Runnable> checks = List.of(CharacterCatalogChecks::strictLoadsPinnedBuiltInCatalogAndRejectsHomebrew,
                CharacterCatalogChecks::customContentIsScopedAndCannotReplaceOfficialIds,
                CharacterCatalogChecks::customReferencesMustResolveToCorrectTypeAndRevision,
                CharacterCatalogChecks::subclassDependsOnClassLevelAndParentAndCustomUnlock,
                CharacterCatalogChecks::provenanceUsesDefinitionIdentityInsteadOfPlayerSuppliedName,
                CharacterCatalogChecks::inconsistentSubclassSchedulesCannotEnterCatalog);
        for (Runnable check : checks) check.run();
        System.out.println("CharacterCatalogChecks: " + checks.size() + "/" + checks.size() + " passed");
    }
}
