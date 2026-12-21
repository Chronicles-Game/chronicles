package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.ClassNumericProgression.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.rules.*;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;

public final class CharacterRuntimeAdvancementChecks {
    private static final AbilityScores SCORES = new AbilityScores(14,14,14,14,14,14);

    private static Campaign custom(int rank) {
        return new Campaign(UUID.randomUUID(),"Custom",new CampaignSettings(
                new RuleSetRef("custom","1",RuleMode.CUSTOM_DND),20,Optional.empty(),rank),GameMode.EXPLORATION);
    }
    private static ClassDefinition cls(String name,Row... rows) {
        return new ClassDefinition(ref(),name,8,rows.length,0,List.of(Map.of()),Set.of(),0,
                Set.of(),Map.of(),Optional.of(new ClassNumericProgression(1,List.of(rows))));
    }
    private static Row row(int level,int rank,int count,boolean pact,int prepared,boolean numericOnly) {
        Casting casting = pact ? Casting.pact(Ability.CHARISMA,2,prepared,new PactSlots(rank,count))
                : Casting.ordinary(Ability.CHARISMA,2,prepared,level,new SpellSlots(Map.of(rank,count)));
        return new Row(level,Map.of("astral.points",level*3),Map.of(),Optional.of(casting),
                Set.of("astral.points"),numericOnly);
    }
    private static ClassLevels levels(ClassDefinition cls,int level) {
        return new ClassLevels(List.of(new ClassLevels.Entry(cls.ref(),level,Optional.empty())));
    }
    private static PlayerCharacter character(Campaign c,int level,long xp,int maxHp,int hp) {
        return new PlayerCharacter(UUID.randomUUID(),c.id(),"Tester",SCORES,new HitPoints(maxHp,hp,2),
                new CharacterProgression(level,xp),new Inventory(c.id(),List.of()));
    }
    private static CharacterRuntimeSnapshot saved(Campaign c,CharacterCatalog cat,ClassLevels levels,PlayerCharacter character) {
        var pools = CharacterCapacity.managedResources(c,cat,levels,character.abilities()).entrySet().stream()
                .map(e -> new ResourcePoolSnapshot(e.getKey(),e.getValue(),e.getValue())).toList();
        return new CharacterRuntimeSnapshot(character,pools,Optional.of(levels));
    }
    private static CharacterState state(Campaign c,CharacterCatalog cat,ClassLevels levels,PlayerCharacter character) {
        return CharacterState.restore(c,saved(c,cat,levels,character),Optional.empty(),cat);
    }

    public static void rankIsSparseAndIndependentOfCharacterLevel() {
        Campaign c = custom(Integer.MAX_VALUE);
        equal(20,c.settings().maxCharacterLevel());
        equal(Integer.MAX_VALUE,c.settings().maxSpellLevel());
        SpellSlots slots = new SpellSlots(Map.of(1,3,Integer.MAX_VALUE,2,7,0));
        equal(2,slots.count(Integer.MAX_VALUE)); equal(0,slots.count(100)); equal(2,slots.counts().size());
        equal(Integer.MAX_VALUE,slots.highestLevel());
        equal(10,SpellSlots.of(0,0,0,0,0,0,0,0,0,1).highestLevel());
        reject(() -> new SpellSlots(Map.of(0,1)));
        reject(() -> new SpellSlots(Map.of(10,-1)));
        equal(9,campaign(RuleMode.STRICT_DND).settings().maxSpellLevel());
        reject(() -> new CampaignSettings(campaign(RuleMode.STRICT_DND).settings().rules(),20,Optional.empty(),10));
        reject(() -> custom(0));
    }
    public static void customRankCapCoversOrdinaryPactAndSharedTables() {
        Campaign c = custom(15);
        ClassDefinition ordinary = cls("Astral",row(1,12,2,false,2,false));
        ClassDefinition pact = cls("Pact Astral",row(1,15,3,true,2,false));
        ClassDefinition other = cls("Stellar",row(1,13,1,false,2,false));
        var table = new MulticlassSlotsDefinition(ref(),"Custom shared",List.of(SpellSlots.of(2),new SpellSlots(Map.of(14,4))));
        CharacterCatalog cat = CharacterCatalog.resolve(c,Optional.of(approved(c,ordinary,pact,other,table)));
        var cap = CharacterCapacity.project(c,cat,levels(ordinary,1),SCORES);
        equal(2,cap.ordinarySlots().count(12));
        equal(new PactSlots(15,3),CharacterCapacity.project(c,cat,levels(pact,1),SCORES).pactSlots().get(pact.ref()));
        equal(4,CharacterCapacity.project(c,cat,new ClassLevels(List.of(levels(ordinary,1).entries().getFirst(),
                levels(other,1).entries().getFirst())),SCORES).ordinarySlots().count(14));
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,cls("Too high",row(1,16,1,false,2,false))))));
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,cls("Too high pact",row(1,16,1,true,2,false))))));
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,new MulticlassSlotsDefinition(ref(),"Too high table",
                List.of(new SpellSlots(Map.of(16,1))))))));
        Campaign changed = new Campaign(c.id(),c.name(),new CampaignSettings(c.settings().rules(),20,Optional.empty(),16),c.mode());
        reject(() -> cat.validateScope(changed));
    }
    public static void lowerCustomCapRejectsUnsupportedOfficialRowsWithoutTruncation() {
        Campaign c = custom(2);
        CharacterCatalog cat = baseline(c);
        ClassDefinition wizard = named(cat,ClassDefinition.class,"Wizard");
        DefinitionRef subclass = named(cat,SubclassDefinition.class,"Evoker").ref();
        equal(2,CharacterCapacity.project(c,cat,new ClassLevels(List.of(
                new ClassLevels.Entry(wizard.ref(),3,Optional.of(subclass)))),SCORES).ordinarySlots().highestLevel());
        reject(() -> CharacterCapacity.project(c,cat,new ClassLevels(List.of(
                new ClassLevels.Entry(wizard.ref(),5,Optional.of(subclass)))),SCORES));
    }
    public static void numericAdvanceUpdatesSameStateAndPreservesSpentResources() {
        Campaign c = custom(15);
        ClassDefinition astral = cls("Astral",row(1,12,2,true,2,false),row(2,13,3,true,2,true),
                row(3,14,4,true,2,true));
        CharacterCatalog cat = CharacterCatalog.resolve(c,Optional.of(approved(c,astral)));
        CharacterState state = state(c,cat,levels(astral,1),character(c,1,900,10,4));
        DefinitionRef pact = CharacterCapacity.pactResourceRef(astral.ref());
        DefinitionRef points = CharacterCapacity.metricResourceRef(astral.ref(),"astral.points");
        DefinitionRef dice = CharacterCapacity.hitDiceResourceRef(astral.ref());
        state.spendResource(pact,1); state.spendResource(points,2); state.spendResource(dice,1);
        DefinitionRef unrelated = ref();
        state.addResource(new ResourcePoolSnapshot(unrelated,4,1));
        state.advanceNumeric(1,astral.ref());
        equal(2,state.level()); equal(17,state.maximumHp()); equal(7,state.currentHp()); equal(2,state.temporaryHp());
        equal(900L,state.experiencePoints()); equal(2,state.resourceAvailable(pact));
        equal(4,state.resourceAvailable(points)); equal(1,state.resourceAvailable(dice)); equal(1,state.resourceAvailable(unrelated));
        equal(levels(astral,2),state.classLevels().orElseThrow());
        var after = state.runtimeSnapshot();
        reject(() -> state.advanceNumeric(1,astral.ref()));
        equal(after,state.runtimeSnapshot());
        CharacterState restored = CharacterState.restore(c,after,Optional.empty(),cat);
        equal(after,restored.runtimeSnapshot());
        restored.advanceNumeric(2,astral.ref());
        equal(3,restored.level());
        equal(3,restored.resourceAvailable(pact));
    }
    public static void missingChoicesAndXpAndOverflowDoNotMutateState() {
        Campaign c = custom(15);
        ClassDefinition astral = cls("Astral",row(1,12,2,false,2,false),row(2,13,3,false,3,true));
        ClassDefinition safe = cls("Safe",row(1,12,2,false,2,false),row(2,12,3,false,2,true));
        CharacterCatalog cat = CharacterCatalog.resolve(c,Optional.of(approved(c,astral,safe)));
        CharacterState choices = state(c,cat,levels(astral,1),character(c,1,300,10,4));
        var first = choices.runtimeSnapshot();
        reject(() -> choices.advanceNumeric(1,astral.ref())); equal(first,choices.runtimeSnapshot());
        CharacterState noXp = state(c,cat,levels(safe,1),character(c,1,299,10,4));
        var second = noXp.runtimeSnapshot();
        reject(() -> noXp.advanceNumeric(1,safe.ref())); equal(second,noXp.runtimeSnapshot());
        CharacterState overflow = state(c,cat,levels(safe,1),character(c,1,300,Integer.MAX_VALUE,4));
        var third = overflow.runtimeSnapshot();
        reject(() -> overflow.advanceNumeric(1,safe.ref())); equal(third,overflow.runtimeSnapshot());
        reject(() -> choices.advanceNumeric(1,safe.ref())); equal(first,choices.runtimeSnapshot());
    }
    public static void officialMilestonesAndUnapprovedNumericRowsFailClosed() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog cat = baseline(c);
        ClassDefinition fighter = named(cat,ClassDefinition.class,"Fighter");
        CharacterState state = state(c,cat,levels(fighter,1),character(c,1,300,12,6));
        var first = state.runtimeSnapshot();
        reject(() -> state.advanceNumeric(1,fighter.ref())); equal(first,state.runtimeSnapshot());
        Campaign custom = custom(15);
        ClassDefinition notApproved = cls("Absent approval",row(1,12,2,false,2,false),row(2,12,3,false,2,false));
        CharacterCatalog customCat = CharacterCatalog.resolve(custom,Optional.of(approved(custom,notApproved)));
        CharacterState pending = state(custom,customCat,levels(notApproved,1),character(custom,1,300,10,4));
        var before = pending.runtimeSnapshot();
        reject(() -> pending.advanceNumeric(1,notApproved.ref())); equal(before,pending.runtimeSnapshot());
    }
    public static void restoreRequiresCatalogAndMatchingAllocationAndResources() {
        Campaign c = custom(15);
        ClassDefinition cls = cls("Astral",row(1,12,2,false,2,false),row(2,12,3,false,2,true));
        CharacterCatalog cat = CharacterCatalog.resolve(c,Optional.of(approved(c,cls)));
        PlayerCharacter p = character(c,1,300,10,4);
        CharacterRuntimeSnapshot correct = saved(c,cat,levels(cls,1),p);
        reject(() -> CharacterState.restore(c,correct,Optional.empty()));
        reject(() -> CharacterState.restore(c,new CharacterRuntimeSnapshot(p,List.of(),Optional.of(levels(cls,1))),Optional.empty(),cat));
        reject(() -> CharacterState.restore(c,new CharacterRuntimeSnapshot(p,correct.resources(),Optional.of(levels(cls,2))),Optional.empty(),cat));
        CharacterState legacy = CharacterState.restore(c,p,Optional.empty());
        reject(() -> legacy.advanceNumeric(1,cls.ref()));
    }
    public static void ordinarySlotsAreIndependentAndNewRankDoesNotRefillOldSlots() {
        Campaign c = custom(15);
        Row first = row(1,12,2,false,2,false);
        Row second = new Row(2,Map.of("astral.points",6),Map.of(),Optional.of(
                Casting.ordinary(Ability.CHARISMA,2,2,2,new SpellSlots(Map.of(12,3,15,1)))),
                Set.of("astral.points"),true);
        ClassDefinition cls = cls("Astral",first,second);
        CharacterCatalog cat = CharacterCatalog.resolve(c,Optional.of(approved(c,cls)));
        CharacterState state = state(c,cat,levels(cls,1),character(c,1,300,10,0));
        DefinitionRef low = CharacterCapacity.ordinarySlotResourceRef(12);
        DefinitionRef high = CharacterCapacity.ordinarySlotResourceRef(15);
        state.spendResource(low,2);
        state.advanceNumeric(1,cls.ref());
        equal(1,state.resourceAvailable(low)); equal(1,state.resourceAvailable(high));
        equal(0,state.currentHp());
        var before = state.runtimeSnapshot();
        reject(() -> state.advanceNumeric(2,cls.ref()));
        equal(before,state.runtimeSnapshot());
    }
    public static void conflictsAndReducedPoolsRejectBeforeCommit() {
        Campaign c = custom(15);
        Row first = row(1,12,2,false,2,false);
        Row second = new Row(2,Map.of("astral.points",6),Map.of(),Optional.of(
                Casting.ordinary(Ability.CHARISMA,2,2,2,new SpellSlots(Map.of(12,3,15,1)))),
                Set.of("astral.points"),true);
        ClassDefinition cls = cls("Astral",first,second);
        ClassDefinition reduced = cls("Reduced",first,row(2,12,1,false,2,true));
        CharacterCatalog cat = CharacterCatalog.resolve(c,Optional.of(approved(c,cls,reduced)));
        CharacterState state = state(c,cat,levels(cls,1),character(c,1,300,10,4));
        state.addResource(new ResourcePoolSnapshot(CharacterCapacity.ordinarySlotResourceRef(15),1,0));
        var before = state.runtimeSnapshot();
        reject(() -> state.advanceNumeric(1,cls.ref())); equal(before,state.runtimeSnapshot());
        CharacterState shrinking = state(c,cat,levels(reduced,1),character(c,1,300,10,4));
        var other = shrinking.runtimeSnapshot();
        reject(() -> shrinking.advanceNumeric(1,reduced.ref())); equal(other,shrinking.runtimeSnapshot());
    }
    public static void customFeatureMilestonesCannotBeSkippedEvenWithNumericApproval() {
        Campaign c = custom(15);
        FeatureDefinition feature = new FeatureDefinition(ref(),"New talent",FeatureKind.CLASS_FEATURE);
        ClassDefinition cls = new ClassDefinition(ref(),"Astral",8,2,0,List.of(Map.of()),Set.of(),0,Set.of(),
                Map.of(2,Set.of(feature.ref())),Optional.of(new ClassNumericProgression(1,List.of(
                        row(1,12,2,false,2,false),row(2,12,3,false,2,true)))));
        CharacterCatalog cat = CharacterCatalog.resolve(c,Optional.of(approved(c,cls,feature)));
        CharacterState state = state(c,cat,levels(cls,1),character(c,1,300,10,4));
        var before = state.runtimeSnapshot();
        reject(() -> state.advanceNumeric(1,cls.ref())); equal(before,state.runtimeSnapshot());
    }
    public static void levelUpPreservesHpRatioRoundedToNearestInteger() {
        Campaign c = custom(15);
        // d6 fixed growth is 4 + Constitution modifier 2 = 6 HP.
        ClassDefinition healer = new ClassDefinition(ref(),"Ratio test class",6,2,0,
                List.of(Map.of()),Set.of(),0,Set.of(),Map.of(),
                Optional.of(new ClassNumericProgression(1,List.of(
                        row(1,12,2,false,2,false),row(2,12,3,false,2,true)))));
        CharacterCatalog cat = CharacterCatalog.resolve(c,Optional.of(approved(c,healer)));
        // Old maximum, old current, new maximum, expected new current.
        int[][] cases = {
                {10,8,16,13},
                {10,10,16,16},
                {10,0,16,0},
                {10,1,16,2},
                {10,5,16,8},
                {12,1,18,2},
                {Integer.MAX_VALUE-6,Integer.MAX_VALUE-7,Integer.MAX_VALUE,Integer.MAX_VALUE-1}
        };
        for (int[] example : cases) {
            CharacterState state = state(c,cat,levels(healer,1),character(c,1,300,example[0],example[1]));
            state.advanceNumeric(1,healer.ref());
            equal(example[2],state.maximumHp());
            equal(example[3],state.currentHp());
            equal(2,state.temporaryHp());
        }
    }
    public static void main(String[] args) {
        List<Runnable> tests = List.of(CharacterRuntimeAdvancementChecks::levelUpPreservesHpRatioRoundedToNearestInteger,
                CharacterRuntimeAdvancementChecks::rankIsSparseAndIndependentOfCharacterLevel,
                CharacterRuntimeAdvancementChecks::customRankCapCoversOrdinaryPactAndSharedTables,
                CharacterRuntimeAdvancementChecks::lowerCustomCapRejectsUnsupportedOfficialRowsWithoutTruncation,
                CharacterRuntimeAdvancementChecks::numericAdvanceUpdatesSameStateAndPreservesSpentResources,
                CharacterRuntimeAdvancementChecks::missingChoicesAndXpAndOverflowDoNotMutateState,
                CharacterRuntimeAdvancementChecks::officialMilestonesAndUnapprovedNumericRowsFailClosed,
                CharacterRuntimeAdvancementChecks::restoreRequiresCatalogAndMatchingAllocationAndResources,
                CharacterRuntimeAdvancementChecks::ordinarySlotsAreIndependentAndNewRankDoesNotRefillOldSlots,
                CharacterRuntimeAdvancementChecks::conflictsAndReducedPoolsRejectBeforeCommit,
                CharacterRuntimeAdvancementChecks::customFeatureMilestonesCannotBeSkippedEvenWithNumericApproval);
        tests.forEach(Runnable::run);
        System.out.println("CharacterRuntimeAdvancementChecks: "+tests.size()+"/"+tests.size()+" passed");
    }
}
