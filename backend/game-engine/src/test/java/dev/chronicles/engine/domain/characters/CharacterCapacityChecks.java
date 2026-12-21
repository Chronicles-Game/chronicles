package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.ClassNumericProgression.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.rules.*;
import java.util.*;
import java.util.stream.IntStream;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;

public final class CharacterCapacityChecks {
    private static final AbilityScores ABILITIES = new AbilityScores(14,14,14,14,14,18);
    private static CharacterCatalog full(Campaign c) {
        return CharacterCatalog.resolve(c,CharacterCatalog.OfficialProfile.PHB_2024,Optional.empty());
    }
    private static ClassLevels.Entry entry(CharacterCatalog c,String cls,int level,String sub) {
        return new ClassLevels.Entry(named(c,ClassDefinition.class,cls).ref(),level,
                Optional.ofNullable(sub).map(s -> named(c,SubclassDefinition.class,s).ref()));
    }
    private static CharacterCapacity.Result project(Campaign campaign,CharacterCatalog c,ClassLevels.Entry... entries) {
        return CharacterCapacity.project(campaign,c,new ClassLevels(List.of(entries)),ABILITIES);
    }
    private static int metric(CharacterCapacity.Result result,String key) {
        return result.classes().getFirst().classValues().get(key);
    }
    public static void allOfficialClassesCoverEveryLevelAndHaveExplicitNumericRows() {
        CharacterCatalog catalog = full(campaign(RuleMode.STRICT_DND));
        equal(12,catalog.definitions(ClassDefinition.class).size());
        for(ClassDefinition c : catalog.definitions(ClassDefinition.class)) {
            ClassNumericProgression p = c.numericProgression().orElseThrow();
            for(int level=1;level<=20;level++) equal(level,p.at(level).level());
            reject(() -> p.at(0)); reject(() -> p.at(21));
        }
    }
    public static void majorMartialResourceAndDieUpgradesAreClassSpecific() {
        Campaign cmp = campaign(RuleMode.STRICT_DND);
        CharacterCatalog c = full(cmp);
        var barbarian = project(cmp,c,entry(c,"Barbarian",17,"Path of the Berserker"));
        equal(6,metric(barbarian,"rage.uses")); equal(4,metric(barbarian,"rage.damage"));
        equal(4,metric(barbarian,"weaponMastery.choices"));
        var fighter = project(cmp,c,entry(c,"Fighter",17,"Champion"));
        equal(4,metric(fighter,"secondWind.uses")); equal(2,metric(fighter,"actionSurge.uses"));
        equal(3,metric(fighter,"indomitable.uses")); equal(3,metric(fighter,"attack.attackCount"));
        var monk = project(cmp,c,entry(c,"Monk",11,"Warrior of the Open Hand"));
        equal(11,metric(monk,"focus.points")); equal(10,metric(monk,"martialArts.dieSides"));
        equal(20,metric(monk,"unarmoredMovement.bonusFeet"));
        var rogue = project(cmp,c,entry(c,"Rogue",9,"Thief"));
        equal(5,metric(rogue,"sneakAttack.dice")); equal(6,metric(rogue,"sneakAttack.dieSides"));
        equal(SpellSlots.of(),rogue.ordinarySlots());
    }
    public static void fullHalfAndPactSpellcastingUseOwnClassTables() {
        Campaign cmp = campaign(RuleMode.STRICT_DND);
        CharacterCatalog c = full(cmp);
        var bard = project(cmp,c,entry(c,"Bard",5,"College of Lore"));
        equal(8,metric(bard,"bardicInspiration.dieSides")); equal(4,metric(bard,"bardicInspiration.uses"));
        var b = bard.classes().getFirst().spellcasting().orElseThrow();
        equal(3,b.cantrips()); equal(9,b.preparedSpells()); equal(SpellSlots.of(4,3,2),bard.ordinarySlots());
        equal(0,bard.pactSlots().size());
        var paladin = project(cmp,c,entry(c,"Paladin",2,null));
        equal(SpellSlots.of(2),paladin.ordinarySlots());
        equal(3,paladin.classes().getFirst().spellcasting().orElseThrow().preparedSpells());
        equal(10,metric(paladin,"layOnHands.points"));
        var sorcerer = project(cmp,c,entry(c,"Sorcerer",17,"Draconic Sorcery"));
        equal(17,metric(sorcerer,"sorcery.points"));
        equal(6,sorcerer.classes().getFirst().spellcasting().orElseThrow().cantrips());
        var warlock = project(cmp,c,entry(c,"Warlock",11,"Fiend Patron"));
        equal(SpellSlots.of(),warlock.ordinarySlots());
        equal(new PactSlots(5,3),warlock.pactSlots().get(entry(c,"Warlock",11,"Fiend Patron").characterClass()));
        equal(7,metric(warlock,"invocations.choices")); equal(1,metric(warlock,"mysticArcanum.choices"));
        var wizard = project(cmp,c,entry(c,"Wizard",20,"Evoker"));
        equal(25,wizard.classes().getFirst().spellcasting().orElseThrow().preparedSpells());
        equal(44,metric(wizard,"spellbook.baseSpells"));
        equal(SpellSlots.of(4,3,3,3,3,2,2,1,1),wizard.ordinarySlots());
    }
    public static void multiclassUsesCeilingForHalfCastersWithoutUnlockingHigherPreparedSpells() {
        Campaign cmp = campaign(RuleMode.STRICT_DND);
        CharacterCatalog c = full(cmp);
        var result = project(cmp,c,entry(c,"Ranger",3,"Hunter"),entry(c,"Sorcerer",3,"Draconic Sorcery"));
        equal(SpellSlots.of(4,3,2),result.ordinarySlots());
        var ranger = result.classes().get(0).spellcasting().orElseThrow();
        var sorcerer = result.classes().get(1).spellcasting().orElseThrow();
        equal(4,ranger.preparedSpells()); equal(1,ranger.highestClassSlotLevel());
        equal(6,sorcerer.preparedSpells()); equal(2,sorcerer.highestClassSlotLevel());
        equal(3,result.ordinarySlots().highestLevel());
    }
    public static void pactMagicDoesNotIncreaseOrdinaryCasterLevelAndOneCasterKeepsOwnTable() {
        Campaign cmp = campaign(RuleMode.STRICT_DND);
        CharacterCatalog c = full(cmp);
        var result = project(cmp,c,entry(c,"Warlock",3,"Archfey Patron"),entry(c,"Wizard",2,null));
        equal(SpellSlots.of(3),result.ordinarySlots());
        equal(new PactSlots(2,2),result.pactSlots().get(entry(c,"Warlock",3,"Archfey Patron").characterClass()));
        var only = project(cmp,c,entry(c,"Paladin",2,null),entry(c,"Fighter",1,null));
        equal(SpellSlots.of(2),only.ordinarySlots());
    }
    public static void thirdCasterUsesOwnTableAloneAndFloorWhenCombined() {
        Campaign cmp = campaign(RuleMode.STRICT_DND);
        CharacterCatalog c = full(cmp);
        var ek = project(cmp,c,entry(c,"Fighter",5,"Eldritch Knight"));
        equal(SpellSlots.of(3),ek.ordinarySlots());
        equal(4,ek.classes().getFirst().spellcasting().orElseThrow().preparedSpells());
        var mixed = project(cmp,c,entry(c,"Fighter",5,"Eldritch Knight"),entry(c,"Wizard",2,null));
        equal(SpellSlots.of(4,2),mixed.ordinarySlots());
        equal(1,mixed.classes().getFirst().spellcasting().orElseThrow().highestClassSlotLevel());
        var trickster = project(cmp,c,entry(c,"Rogue",10,"Arcane Trickster"));
        equal(4,trickster.classes().getFirst().spellcasting().orElseThrow().cantrips());
        equal(7,trickster.classes().getFirst().spellcasting().orElseThrow().preparedSpells());
        equal(SpellSlots.of(4,3),trickster.ordinarySlots());
        var other = project(cmp,c,entry(c,"Fighter",5,"Champion"));
        equal(SpellSlots.of(),other.ordinarySlots());
    }
    public static void customExplicitClassAndSharedSlotsAboveTwentyAreValidated() {
        Campaign campaign = new Campaign(UUID.randomUUID(),"Custom",new CampaignSettings(
                new RuleSetRef("custom","1",RuleMode.CUSTOM_DND),25,Optional.of(ref())),GameMode.EXPLORATION);
        ClassNumericProgression p = new ClassNumericProgression(1,IntStream.rangeClosed(1,24).mapToObj(level ->
                new Row(level,Map.of("astral.points",level*2),Map.of(),Optional.of(
                        Casting.ordinary(Ability.WISDOM,2,level,level,SpellSlots.of(5,4,3,2,1))))).toList());
        ClassDefinition astral = new ClassDefinition(ref(),"Custom Astral",10,24,0,List.of(Map.of()),Set.of(),0,
                Set.of(),Map.of(),Optional.of(p));
        var bundle = approved(campaign,astral);
        CharacterCatalog c = CharacterCatalog.resolve(campaign,Optional.of(bundle));
        var a = new ClassLevels.Entry(astral.ref(),21,Optional.empty());
        equal(42,metric(project(campaign,c,a),"astral.points"));
        equal(SpellSlots.of(5,4,3,2,1),project(campaign,c,a).ordinarySlots());
        reject(() -> project(campaign,c,a,entry(c,"Wizard",1,null)));
        List<SpellSlots> shared = IntStream.rangeClosed(1,25).mapToObj(i -> SpellSlots.of(i,1)).toList();
        var table = new MulticlassSlotsDefinition(ref(),"Astral shared slots",shared);
        CharacterCatalog extended = CharacterCatalog.resolve(campaign,Optional.of(approved(campaign,astral,table)));
        equal(SpellSlots.of(22,1),project(campaign,extended,a,entry(extended,"Wizard",1,null)).ordinarySlots());
        reject(() -> CharacterCatalog.resolve(campaign,Optional.of(approved(campaign,astral,table,
                new MulticlassSlotsDefinition(ref(),"Second table",shared)))));
        Campaign strict = campaign(RuleMode.STRICT_DND);
        reject(() -> CharacterCatalog.resolve(strict,Optional.of(approved(strict,table))));
    }
    public static void invalidOrMissingNumericDataCannotPretendToBeComplete() {
        Campaign cmp = campaign(RuleMode.CUSTOM_DND);
        reject(() -> SpellSlots.of(1,-1)); reject(() -> SpellSlots.of(1,1,1,1,1,1,1,1,1,1));
        reject(() -> new PactSlots(0,1));
        reject(() -> new Row(1,Map.of("bad",-1),Map.of(),Optional.empty()));
        reject(() -> new Row(1,Map.of("same",2),Map.of("same",Ability.CHARISMA),Optional.empty()));
        reject(() -> new ClassNumericProgression(1,List.of(new Row(2,Map.of(),Map.of(),Optional.empty()))));
        var missing = new ClassDefinition(ref(),"Unspecified",8,20,0,List.of(Map.of()),Set.of(),0,Set.of(),Map.of());
        CharacterCatalog c = CharacterCatalog.resolve(cmp,Optional.of(approved(cmp,missing)));
        reject(() -> project(cmp,c,new ClassLevels.Entry(missing.ref(),1,Optional.empty())));
        var wrong = new ClassNumericProgression(1,List.of(new Row(1,Map.of(),Map.of(),Optional.empty())));
        reject(() -> new ClassDefinition(ref(),"Partial",8,2,0,List.of(Map.of()),Set.of(),0,Set.of(),Map.of(),Optional.of(wrong)));
        Campaign strict = campaign(RuleMode.STRICT_DND);
        CharacterCatalog base = full(strict);
        reject(() -> project(cmp,base,entry(base,"Wizard",1,null)));
    }
    public static void subclassNumericDefinitionCannotDeclareAmbiguousCastingOrWrongCoverage() {
        Campaign cmp = campaign(RuleMode.CUSTOM_DND);
        ClassNumericProgression p = new ClassNumericProgression(1,List.of(
                new Row(1,Map.of(),Map.of(),Optional.of(Casting.ordinary(Ability.WISDOM,2,2,1,SpellSlots.of(2)))),
                new Row(2,Map.of(),Map.of(),Optional.of(Casting.ordinary(Ability.WISDOM,2,3,2,SpellSlots.of(3))))));
        ClassDefinition cls = new ClassDefinition(ref(),"Mystic",8,2,2,List.of(Map.of()),
                Set.of(),0,Set.of(),Map.of(),Optional.of(p));
        var overlap = new ClassNumericProgression(2,List.of(new Row(2,Map.of(),Map.of(),
                Optional.of(Casting.pact(Ability.CHARISMA,2,2,new PactSlots(1,2))))));
        SubclassDefinition ambiguous = new SubclassDefinition(ref(),"Ambiguous",cls.ref(),Map.of(),Optional.of(overlap));
        reject(() -> CharacterCatalog.resolve(cmp,Optional.of(approved(cmp,cls,ambiguous))));
        SubclassDefinition wrongRange = new SubclassDefinition(ref(),"Wrong range",cls.ref(),Map.of(),Optional.of(p));
        reject(() -> CharacterCatalog.resolve(cmp,Optional.of(approved(cmp,cls,wrongRange))));
        var subValues = new ClassNumericProgression(2,List.of(new Row(2,Map.of("custom.uses",4),Map.of(),Optional.empty())));
        SubclassDefinition accepted = new SubclassDefinition(ref(),"Accepted",cls.ref(),Map.of(),Optional.of(subValues));
        CharacterCatalog c = CharacterCatalog.resolve(cmp,Optional.of(approved(cmp,cls,accepted)));
        var result = project(cmp,c,new ClassLevels.Entry(cls.ref(),2,Optional.of(accepted.ref())));
        equal(4,result.classes().getFirst().subclassValues().get("custom.uses"));
        equal(SpellSlots.of(3),result.ordinarySlots());
    }

    public static void projectedAdvancementRecalculatesCapacityWithoutChangingCharacterOrAbilityScores() {
        Campaign cmp = campaign(RuleMode.STRICT_DND);
        CharacterCatalog c = full(cmp);
        ClassLevels levels = new ClassLevels(List.of(entry(c,"Bard",4,"College of Lore")));
        AbilityScores lowCharisma = new AbilityScores(10,10,10,10,10,8);
        PlayerCharacter character = new PlayerCharacter(UUID.randomUUID(),cmp.id(),"Bard",lowCharisma,
                new HitPoints(21,13,0),new CharacterProgression(4,6500),new Inventory(cmp.id(),List.of()));
        var before = CharacterCapacity.project(cmp,c,levels,lowCharisma);
        var plan = ClassAdvancement.plan(cmp,c,character,levels,levels.entries().getFirst().characterClass(),
                Optional.empty(),Optional.empty());
        var after = CharacterCapacity.project(cmp,c,plan.nextLevels(),lowCharisma);
        equal(1,metric(before,"bardicInspiration.uses"));
        equal(1,metric(after,"bardicInspiration.uses"));
        equal(6,metric(before,"bardicInspiration.dieSides"));
        equal(8,metric(after,"bardicInspiration.dieSides"));
        equal(SpellSlots.of(4,3),before.ordinarySlots());
        equal(SpellSlots.of(4,3,2),after.ordinarySlots());
        equal(4,character.progression().level()); equal(13,character.hitPoints().current());
    }
    public static void main(String[] args) {
        List<Runnable> tests = List.of(CharacterCapacityChecks::allOfficialClassesCoverEveryLevelAndHaveExplicitNumericRows,
                CharacterCapacityChecks::majorMartialResourceAndDieUpgradesAreClassSpecific,
                CharacterCapacityChecks::fullHalfAndPactSpellcastingUseOwnClassTables,
                CharacterCapacityChecks::multiclassUsesCeilingForHalfCastersWithoutUnlockingHigherPreparedSpells,
                CharacterCapacityChecks::pactMagicDoesNotIncreaseOrdinaryCasterLevelAndOneCasterKeepsOwnTable,
                CharacterCapacityChecks::thirdCasterUsesOwnTableAloneAndFloorWhenCombined,
                CharacterCapacityChecks::customExplicitClassAndSharedSlotsAboveTwentyAreValidated,
                CharacterCapacityChecks::invalidOrMissingNumericDataCannotPretendToBeComplete,
                CharacterCapacityChecks::subclassNumericDefinitionCannotDeclareAmbiguousCastingOrWrongCoverage,
                CharacterCapacityChecks::projectedAdvancementRecalculatesCapacityWithoutChangingCharacterOrAbilityScores);
        for (Runnable test : tests) test.run();
        System.out.println("CharacterCapacityChecks: "+tests.size()+"/"+tests.size()+" passed");
    }
}
