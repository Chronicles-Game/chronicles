package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.rules.*;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;

public final class ClassAdvancementChecks {
    private static PlayerCharacter character(Campaign campaign,int level,long xp,AbilityScores abilities) {
        return new PlayerCharacter(UUID.randomUUID(),campaign.id(),"Val",abilities,
                new HitPoints(20,12,0),new CharacterProgression(level,xp),new Inventory(campaign.id(),List.of()));
    }
    private static DefinitionRef id(CharacterCatalog catalog,Class<? extends CharacterDefinition> type,String name) {
        return named(catalog,type,name).ref();
    }

    public static void subclassUnlockUsesClassLevelAndMandatorySelection() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog catalog = CharacterCatalog.resolve(c,CharacterCatalog.OfficialProfile.PHB_2024,Optional.empty());
        DefinitionRef warlock = id(catalog,ClassDefinition.class,"Warlock");
        DefinitionRef wizard = id(catalog,ClassDefinition.class,"Wizard");
        DefinitionRef archfey = id(catalog,SubclassDefinition.class,"Archfey Patron");
        ClassLevels current = new ClassLevels(List.of(new ClassLevels.Entry(warlock,2,Optional.empty()),
                new ClassLevels.Entry(wizard,1,Optional.empty())));
        PlayerCharacter character = character(c,3,2700,new AbilityScores(8,10,14,14,10,16));
        reject(() -> ClassAdvancement.plan(c,catalog,character,current,warlock,Optional.empty(),Optional.empty()));
        reject(() -> ClassAdvancement.plan(c,catalog,character,current,wizard,Optional.of(archfey),Optional.empty()));
        ClassAdvancement.Plan plan = ClassAdvancement.plan(c,catalog,character,current,warlock,Optional.of(archfey),Optional.empty());
        equal(4,plan.nextLevels().totalLevel());
        equal(3,plan.nextLevels().entries().getFirst().level());
        equal(Optional.of(archfey),plan.nextLevels().entries().getFirst().subclass());
        equal(2,plan.proficiencyBonus());
        equal(7,plan.fixedBaseHpIncrease());
        equal(8,plan.hitDieSides());
        // Planning never mutates the saved character or the prior allocation.
        equal(3,current.totalLevel()); equal(12,character.hitPoints().current()); equal(20,character.hitPoints().maximum());
    }

    public static void multiclassingRequiresAbilityMinimumsOfExistingAndNewClasses() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog catalog = baseline(c);
        DefinitionRef fighter = id(catalog,ClassDefinition.class,"Fighter");
        DefinitionRef wizard = id(catalog,ClassDefinition.class,"Wizard");
        ClassLevels levels = ClassLevels.start(catalog,fighter,Optional.empty());
        PlayerCharacter eligible = character(c,1,300,new AbilityScores(8,14,14,13,10,10));
        ClassAdvancement.Plan plan = ClassAdvancement.plan(c,catalog,eligible,levels,wizard,Optional.empty(),Optional.empty());
        equal(2,plan.nextLevels().totalLevel());
        equal(fighter,plan.nextLevels().entries().getFirst().characterClass());
        equal(wizard,plan.nextLevels().entries().get(1).characterClass());
        equal(6,plan.fixedBaseHpIncrease());
        equal(true,plan.declaredFeatureRefs().contains(id(catalog,FeatureDefinition.class,"Arcane Recovery")));
        equal(6,plan.hitDieSides());
        PlayerCharacter lowOld = character(c,1,300,new AbilityScores(12,12,14,13,10,10));
        PlayerCharacter lowNew = character(c,1,300,new AbilityScores(14,14,14,12,10,10));
        reject(() -> ClassAdvancement.plan(c,catalog,lowOld,levels,wizard,Optional.empty(),Optional.empty()));
        reject(() -> ClassAdvancement.plan(c,catalog,lowNew,levels,wizard,Optional.empty(),Optional.empty()));
        // Remaining in the initial class does not impose multiclass-only ability requirements.
        equal(2,ClassAdvancement.plan(c,catalog,lowOld,levels,fighter,Optional.empty(),Optional.empty()).nextLevels().totalLevel());
    }

    public static void totalLevelXpCampaignScopeAndRestoredAllocationAreChecked() {
        Campaign c = campaign(RuleMode.STRICT_DND);
        CharacterCatalog catalog = baseline(c);
        DefinitionRef fighter = id(catalog,ClassDefinition.class,"Fighter");
        ClassLevels levels = ClassLevels.start(catalog,fighter,Optional.empty());
        AbilityScores scores = new AbilityScores(13,12,14,10,8,10);
        reject(() -> ClassAdvancement.plan(c,catalog,character(c,1,299,scores),levels,fighter,Optional.empty(),Optional.empty()));
        reject(() -> ClassAdvancement.plan(c,catalog,character(c,2,900,scores),levels,fighter,Optional.empty(),Optional.empty()));
        reject(() -> ClassAdvancement.plan(c,catalog,character(campaign(RuleMode.STRICT_DND),1,300,scores),levels,fighter,Optional.empty(),Optional.empty()));
        reject(() -> new ClassLevels(List.of(new ClassLevels.Entry(fighter,1,Optional.empty()),new ClassLevels.Entry(fighter,1,Optional.empty()))));
        DefinitionRef champion = id(catalog,SubclassDefinition.class,"Champion");
        ClassLevels capped = new ClassLevels(List.of(new ClassLevels.Entry(fighter,20,Optional.of(champion))));
        reject(() -> ClassAdvancement.plan(c,catalog,character(c,20,1000000,scores),capped,fighter,Optional.empty(),Optional.empty()));
        ClassLevels missing = new ClassLevels(List.of(new ClassLevels.Entry(fighter,3,Optional.empty())));
        reject(() -> ClassAdvancement.plan(c,catalog,character(c,3,2700,scores),missing,fighter,Optional.empty(),Optional.empty()));
    }

    public static void customProgressionCanPlanLevelAboveTwentyOnlyWithExplicitClassAndXpRules() {
        DefinitionRef progressRef = ref();
        Campaign c = new Campaign(UUID.randomUUID(),"Extended",new CampaignSettings(
                new RuleSetRef("custom","1",RuleMode.CUSTOM_DND),25,Optional.of(progressRef)),GameMode.EXPLORATION);
        List<ProgressionStep> steps = new ArrayList<>();
        for(int level=1;level<=25;level++) steps.add(new ProgressionStep(level,100L*(level-1),3+(level-1)/5));
        CustomProgression progression = new CustomProgression(progressRef,steps);
        ClassDefinition custom = new ClassDefinition(ref(),"Astral Knight",14,25,0,
                List.of(Map.of()),Set.of(),0,Set.of(),Map.of());
        CharacterCatalog catalog = CharacterCatalog.resolve(c,Optional.of(approved(c,custom)));
        ClassLevels levels = new ClassLevels(List.of(new ClassLevels.Entry(custom.ref(),20,Optional.empty())));
        PlayerCharacter player = character(c,20,2000,new AbilityScores(10,10,14,10,10,10));
        ClassAdvancement.Plan plan = ClassAdvancement.plan(c,catalog,player,levels,custom.ref(),Optional.empty(),Optional.of(progression));
        equal(21,plan.nextLevels().totalLevel());
        equal(10,plan.fixedBaseHpIncrease());
        equal(7,plan.proficiencyBonus());
        reject(() -> ClassAdvancement.plan(c,catalog,player,levels,custom.ref(),Optional.empty(),Optional.empty()));
    }

    public static void main(String[] args) {
        List<Runnable> checks = List.of(ClassAdvancementChecks::subclassUnlockUsesClassLevelAndMandatorySelection,
                ClassAdvancementChecks::multiclassingRequiresAbilityMinimumsOfExistingAndNewClasses,
                ClassAdvancementChecks::totalLevelXpCampaignScopeAndRestoredAllocationAreChecked,
                ClassAdvancementChecks::customProgressionCanPlanLevelAboveTwentyOnlyWithExplicitClassAndXpRules);
        for (Runnable check : checks) check.run();
        System.out.println("ClassAdvancementChecks: "+checks.size()+"/"+checks.size()+" passed");
    }
}
