package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.CharacterCreation.*;
import dev.chronicles.engine.domain.rules.*;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;
import static dev.chronicles.engine.domain.characters.CharacterCreationChecks.*;

public final class CharacterExpansionChecks {
    private static CharacterCatalog phb(Campaign c) {
        return CharacterCatalog.resolve(c,CharacterCatalog.OfficialProfile.PHB_2024,Optional.empty());
    }

    public static void fullOfficialCatalogAddsAllFourSubclassesPerClassAndKeepsSrdIds() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog base = baseline(c), full = phb(c);
        equal(12,full.definitions(ClassDefinition.class).size());
        equal(48,full.definitions(SubclassDefinition.class).size());
        equal(10,full.definitions(SpeciesDefinition.class).size());
        equal(16,full.definitions(BackgroundDefinition.class).size());
        equal(18,full.definitions(SkillDefinition.class).size());
        equal(19,full.definitions(LanguageDefinition.class).size());
        for (ClassDefinition cls : full.definitions(ClassDefinition.class)) {
            equal(0,full.eligibleSubclasses(cls.ref(),2).size());
            equal(4,full.eligibleSubclasses(cls.ref(),3).size());
        }
        ClassDefinition warlock = named(full,ClassDefinition.class,"Warlock");
        equal(Set.of("Fiend Patron","Archfey Patron","Celestial Patron","Great Old One Patron"),
                new HashSet<>(full.eligibleSubclasses(warlock.ref(),3).stream().map(SubclassDefinition::name).toList()));
        equal(named(base,SubclassDefinition.class,"Fiend Patron").ref(),named(full,SubclassDefinition.class,"Fiend Patron").ref());
        equal(CharacterCatalog.Source.SRD_5_2_1,full.sourceOf(warlock.ref()));
        SubclassDefinition archfey = named(full,SubclassDefinition.class,"Archfey Patron");
        equal(CharacterCatalog.Source.PHB_2024,full.sourceOf(archfey.ref()));
        reject(() -> base.require(archfey.ref(),SubclassDefinition.class));
        full.validateSubclass(warlock.ref(),3,archfey.ref());
        reject(() -> full.validateSubclass(named(full,ClassDefinition.class,"Fighter").ref(),3,archfey.ref()));
    }

    public static void strictStillRejectsHomebrewAndCustomMayUseFullOfficialCatalog() {
        Campaign strict = campaign(RuleMode.STRICT_DND);
        LanguageDefinition language = new LanguageDefinition(ref(),"Star Speech",true);
        reject(() -> CharacterCatalog.resolve(strict,CharacterCatalog.OfficialProfile.PHB_2024,
                Optional.of(approved(strict,language))));
        Campaign custom = campaign(RuleMode.CUSTOM_DND);
        CharacterCatalog catalog = CharacterCatalog.resolve(custom,CharacterCatalog.OfficialProfile.PHB_2024,
                Optional.of(approved(custom,language)));
        equal(48,catalog.definitions(SubclassDefinition.class).size());
        equal(20,catalog.definitions(LanguageDefinition.class).size());
        equal(CharacterCatalog.Source.CAMPAIGN_CUSTOM,catalog.sourceOf(language.ref()));
        SpeciesDefinition aasimar = named(catalog,SpeciesDefinition.class,"Aasimar");
        // Reserved official identity must not be repurposed even if the extension is disabled.
        LanguageDefinition impostor = new LanguageDefinition(new DefinitionRef(aasimar.ref().id(),2),"Fake",true);
        reject(() -> CharacterCatalog.resolve(custom,Optional.of(approved(custom,impostor))));
        reject(() -> CharacterCatalog.resolve(custom,CharacterCatalog.OfficialProfile.PHB_2024,
                Optional.of(approved(custom,impostor))));
    }

    public static void newBackgroundCanBeSelectedThroughSameCreationRules() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog catalog = phb(c);
        Draft d = new Draft(id(catalog,ClassDefinition.class,"Fighter"),Optional.empty(),
                id(catalog,SpeciesDefinition.class,"Aasimar"),Size.SMALL,id(catalog,BackgroundDefinition.class,"Noble"),
                AbilityMethod.STANDARD_ARRAY,new AbilityScores(15,14,13,12,10,8),
                Map.of(Ability.STRENGTH,2,Ability.CHARISMA,1),
                List.of(id(catalog,SkillDefinition.class,"Athletics"),id(catalog,SkillDefinition.class,"Perception")),
                languages(catalog));
        Preview p = CharacterCreation.preview(c,catalog,d,List.of(),Optional.empty());
        equal(new AbilityScores(17,14,13,12,10,9),p.abilities());
        equal(11,p.baseStartingHp());
        equal(30,p.baseSpeedFeet());
        equal(ProficiencyRank.PROFICIENT,p.skills().ranks().get(id(catalog,SkillDefinition.class,"History")));
        equal(ProficiencyRank.PROFICIENT,p.skills().ranks().get(id(catalog,SkillDefinition.class,"Persuasion")));
        equal(true,p.declaredFeatureRefs().contains(id(catalog,FeatureDefinition.class,"Skilled")));
        reject(() -> CharacterCreation.preview(c,baseline(c),d,List.of(),Optional.empty()));
        BackgroundDefinition guard = named(catalog,BackgroundDefinition.class,"Guard");
        BackgroundDefinition criminal = named(catalog,BackgroundDefinition.class,"Criminal");
        equal(criminal.originFeatRefs(),guard.originFeatRefs());
    }

    public static void lineagesResolveOnlyForTheirSpeciesAndWoodElfChangesSpeed() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog catalog = baseline(c);
        DefinitionRef elf = id(catalog,SpeciesDefinition.class,"Elf");
        DefinitionRef gnome = id(catalog,SpeciesDefinition.class,"Gnome");
        DefinitionRef dragonborn = id(catalog,SpeciesDefinition.class,"Dragonborn");
        DefinitionRef goliath = id(catalog,SpeciesDefinition.class,"Goliath");
        DefinitionRef tiefling = id(catalog,SpeciesDefinition.class,"Tiefling");
        equal(3,catalog.lineagesFor(elf).size());
        equal(2,catalog.lineagesFor(gnome).size());
        equal(10,catalog.lineagesFor(dragonborn).size());
        equal(6,catalog.lineagesFor(goliath).size());
        equal(3,catalog.lineagesFor(tiefling).size());
        equal(24,catalog.definitions(LineageDefinition.class).size());
        DefinitionRef wood = id(catalog,LineageDefinition.class,"Wood Elf");
        DefinitionRef high = id(catalog,LineageDefinition.class,"High Elf");
        DefinitionRef wrong = id(catalog,LineageDefinition.class,"Forest Gnome");
        Draft d = criminal(catalog,increases(),classSkills(catalog),languages(catalog));
        Draft woodDraft = withSpeciesAndLineage(d,elf,Size.MEDIUM,Optional.of(wood),Optional.of(Ability.WISDOM));
        equal(35,CharacterCreation.preview(c,catalog,woodDraft,List.of(),Optional.empty()).baseSpeedFeet());
        equal(30,CharacterCreation.preview(c,catalog,withSpeciesAndLineage(d,elf,Size.MEDIUM,Optional.of(high),Optional.of(Ability.INTELLIGENCE)),List.of(),Optional.empty()).baseSpeedFeet());
        reject(() -> CharacterCreation.preview(c,catalog,withSpeciesAndLineage(d,elf,Size.MEDIUM,Optional.empty()),List.of(),Optional.empty()));
        reject(() -> CharacterCreation.preview(c,catalog,withSpeciesAndLineage(d,elf,Size.MEDIUM,Optional.of(wrong)),List.of(),Optional.empty()));
        reject(() -> CharacterCreation.preview(c,catalog,withSpeciesAndLineage(d,d.species(),Size.MEDIUM,Optional.of(wood)),List.of(),Optional.empty()));
        reject(() -> CharacterCreation.preview(c,catalog,withSpeciesAndLineage(d,elf,Size.MEDIUM,
                Optional.of(new DefinitionRef(wood.id(),2))),List.of(),Optional.empty()));
    }

    public static void customLineageUsesExplicitRulesAndRejectsDanglingParent() {
        Campaign c = campaign(RuleMode.CUSTOM_DND);
        SpeciesDefinition species = new SpeciesDefinition(ref(),"Moonkin",Set.of(Size.MEDIUM),30,Set.of());
        LineageDefinition swift = new LineageDefinition(ref(),"Skyborn",species.ref(),OptionalInt.of(45),Set.of());
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,swift))));
        CharacterCatalog catalog = CharacterCatalog.resolve(c,Optional.of(approved(c,species,swift)));
        equal(List.of(swift),catalog.lineagesFor(species.ref()));
        Draft d = criminal(catalog,increases(),classSkills(catalog),languages(catalog));
        Draft choice = withSpeciesAndLineage(d,species.ref(),Size.MEDIUM,Optional.of(swift.ref()));
        equal(45,CharacterCreation.preview(c,catalog,choice,List.of(),Optional.empty()).baseSpeedFeet());
        reject(() -> CharacterCreation.preview(c,catalog,withSpeciesAndLineage(d,species.ref(),Size.MEDIUM,Optional.empty()),List.of(),Optional.empty()));
        reject(() -> new LineageDefinition(ref(),"Invalid",species.ref(),OptionalInt.of(-1),Set.of()));
    }

    public static void lineageSpellcastingAbilityMustBeExplicitAndFromAllowedOptions() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog catalog = baseline(c);
        Draft d = criminal(catalog,increases(),classSkills(catalog),languages(catalog));
        DefinitionRef elf = id(catalog,SpeciesDefinition.class,"Elf");
        DefinitionRef wood = id(catalog,LineageDefinition.class,"Wood Elf");
        equal(Set.of(Ability.INTELLIGENCE,Ability.WISDOM,Ability.CHARISMA),
                catalog.require(wood,LineageDefinition.class).spellcastingAbilities());
        reject(() -> CharacterCreation.preview(c,catalog,withSpeciesAndLineage(d,elf,Size.MEDIUM,Optional.of(wood)),List.of(),Optional.empty()));
        reject(() -> CharacterCreation.preview(c,catalog,withSpeciesAndLineage(d,elf,Size.MEDIUM,Optional.of(wood),Optional.of(Ability.STRENGTH)),List.of(),Optional.empty()));
        Draft valid = withSpeciesAndLineage(d,elf,Size.MEDIUM,Optional.of(wood),Optional.of(Ability.CHARISMA));
        equal(Optional.of(Ability.CHARISMA),CharacterCreation.preview(c,catalog,valid,List.of(),Optional.empty()).draft().lineageSpellcastingAbility());
        DefinitionRef dragonborn = id(catalog,SpeciesDefinition.class,"Dragonborn");
        DefinitionRef gold = id(catalog,LineageDefinition.class,"Gold");
        reject(() -> CharacterCreation.preview(c,catalog,withSpeciesAndLineage(d,dragonborn,Size.MEDIUM,Optional.of(gold),Optional.of(Ability.WISDOM)),List.of(),Optional.empty()));
        equal(30,CharacterCreation.preview(c,catalog,withSpeciesAndLineage(d,dragonborn,Size.MEDIUM,Optional.of(gold)),List.of(),Optional.empty()).baseSpeedFeet());
    }

    private static Draft withSpeciesAndLineage(Draft d,DefinitionRef species,Size size,Optional<DefinitionRef> lineage) {
        return withSpeciesAndLineage(d,species,size,lineage,Optional.empty());
    }
    private static Draft withSpeciesAndLineage(Draft d,DefinitionRef species,Size size,Optional<DefinitionRef> lineage,
                                               Optional<Ability> ability) {
        return new Draft(d.characterClass(),d.subclass(),species,size,d.background(),d.abilityMethod(),d.baseAbilities(),
                d.abilityIncreases(),d.classSkills(),d.additionalLanguages(),lineage,ability);
    }

    public static void main(String[] args) {
        List<Runnable> checks = List.of(CharacterExpansionChecks::fullOfficialCatalogAddsAllFourSubclassesPerClassAndKeepsSrdIds,
                CharacterExpansionChecks::strictStillRejectsHomebrewAndCustomMayUseFullOfficialCatalog,
                CharacterExpansionChecks::newBackgroundCanBeSelectedThroughSameCreationRules,
                CharacterExpansionChecks::lineagesResolveOnlyForTheirSpeciesAndWoodElfChangesSpeed,
                CharacterExpansionChecks::customLineageUsesExplicitRulesAndRejectsDanglingParent,
                CharacterExpansionChecks::lineageSpellcastingAbilityMustBeExplicitAndFromAllowedOptions);
        for (Runnable check : checks) check.run();
        System.out.println("CharacterExpansionChecks: "+checks.size()+"/"+checks.size()+" passed");
    }
}
