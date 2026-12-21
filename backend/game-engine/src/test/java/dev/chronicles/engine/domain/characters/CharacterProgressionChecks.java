package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.rules.*;
import java.util.*;
import java.util.stream.Collectors;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;

public final class CharacterProgressionChecks {
    private static CharacterCatalog full(Campaign c) {
        return CharacterCatalog.resolve(c,CharacterCatalog.OfficialProfile.PHB_2024,Optional.empty());
    }
    private static Set<String> names(CharacterCatalog c,Set<DefinitionRef> refs) {
        return refs.stream().map(r -> c.require(r,FeatureDefinition.class).name()).collect(Collectors.toSet());
    }
    private static Set<String> namesAt(CharacterCatalog c,Map<Integer,Set<DefinitionRef>> schedule,int level) {
        return names(c,schedule.getOrDefault(level,Set.of()));
    }
    private static PlayerCharacter player(Campaign c,int level,long xp) {
        return new PlayerCharacter(UUID.randomUUID(),c.id(),"Hero",new AbilityScores(14,14,14,14,14,16),
                new HitPoints(20,12,0),new CharacterProgression(level,xp),new Inventory(c.id(),List.of()));
    }
    public static void allTwelveClassesHaveCorrectDistinctCapstoneOrFinalSubclassLevel() {
        CharacterCatalog c = baseline(campaign(RuleMode.STRICT_DND));
        Map<String,String> expected = Map.ofEntries(
                Map.entry("Barbarian","Primal Champion"),Map.entry("Bard","Words of Creation"),
                Map.entry("Cleric","Greater Divine Intervention"),Map.entry("Druid","Archdruid"),
                Map.entry("Fighter","Three Extra Attacks"),Map.entry("Monk","Body and Mind"),
                Map.entry("Ranger","Foe Slayer"),Map.entry("Rogue","Stroke of Luck"),
                Map.entry("Sorcerer","Arcane Apotheosis"),Map.entry("Warlock","Eldritch Master"),
                Map.entry("Wizard","Signature Spells"));
        for (var entry : expected.entrySet()) {
            ClassDefinition cls = named(c,ClassDefinition.class,entry.getKey());
            equal(Set.of(entry.getValue()),namesAt(c,cls.declaredFeaturesByLevel(),20));
        }
        SubclassDefinition devotion = named(c,SubclassDefinition.class,"Oath of Devotion");
        equal(Set.of("Holy Nimbus"),namesAt(c,devotion.declaredFeaturesByLevel(),20));
        equal(Set.of(),namesAt(c,named(c,ClassDefinition.class,"Paladin").declaredFeaturesByLevel(),20));
    }
    public static void allOfficialSubclassSchedulesUseTheirOwnClassMilestones() {
        CharacterCatalog c = full(campaign(RuleMode.STRICT_DND));
        Map<String,Set<Integer>> levels = Map.ofEntries(
                Map.entry("Barbarian",Set.of(3,6,10,14)),Map.entry("Bard",Set.of(3,6,14)),
                Map.entry("Cleric",Set.of(3,6,17)),Map.entry("Druid",Set.of(3,6,10,14)),
                Map.entry("Fighter",Set.of(3,7,10,15,18)),Map.entry("Monk",Set.of(3,6,11,17)),
                Map.entry("Paladin",Set.of(3,7,15,20)),Map.entry("Ranger",Set.of(3,7,11,15)),
                Map.entry("Rogue",Set.of(3,9,13,17)),Map.entry("Sorcerer",Set.of(3,6,14,18)),
                Map.entry("Warlock",Set.of(3,6,10,14)),Map.entry("Wizard",Set.of(3,6,10,14)));
        equal(48,c.definitions(SubclassDefinition.class).size());
        for (SubclassDefinition sub : c.definitions(SubclassDefinition.class)) {
            ClassDefinition cls = c.require(sub.parentClass(),ClassDefinition.class);
            equal(levels.get(cls.name()),sub.declaredFeaturesByLevel().keySet());
            for (Set<DefinitionRef> refs : sub.declaredFeaturesByLevel().values()) {
                if(refs.isEmpty()) throw new AssertionError("Missing features for "+sub.name());
                for (DefinitionRef ref : refs) equal(FeatureKind.SUBCLASS_FEATURE,c.require(ref,FeatureDefinition.class).kind());
            }
        }
    }
    public static void fighterLevelFivePlanUnlocksOnlyThatLevelsFeatures() {
        Campaign campaign = campaign(RuleMode.STRICT_DND);
        CharacterCatalog c = baseline(campaign);
        ClassDefinition fighter = named(c,ClassDefinition.class,"Fighter");
        SubclassDefinition champion = named(c,SubclassDefinition.class,"Champion");
        ClassLevels levels = new ClassLevels(List.of(new ClassLevels.Entry(fighter.ref(),4,Optional.of(champion.ref()))));
        ClassAdvancement.Plan plan = ClassAdvancement.plan(campaign,c,player(campaign,4,6500),levels,
                fighter.ref(),Optional.empty(),Optional.empty());
        equal(Set.of("Extra Attack","Tactical Shift"),names(c,plan.declaredFeatureRefs()));
        equal(3,plan.proficiencyBonus());
        equal(5,plan.nextLevels().totalLevel());
    }
    public static void multiclassWarlockSubclassGrantsOnlyItsFeatures() {
        Campaign campaign = campaign(RuleMode.STRICT_DND);
        CharacterCatalog c = full(campaign);
        ClassDefinition w = named(c,ClassDefinition.class,"Warlock");
        ClassDefinition wizard = named(c,ClassDefinition.class,"Wizard");
        SubclassDefinition archfey = named(c,SubclassDefinition.class,"Archfey Patron");
        ClassLevels levels = new ClassLevels(List.of(new ClassLevels.Entry(w.ref(),2,Optional.empty()),
                new ClassLevels.Entry(wizard.ref(),1,Optional.empty())));
        ClassAdvancement.Plan plan = ClassAdvancement.plan(campaign,c,player(campaign,3,2700),levels,
                w.ref(),Optional.of(archfey.ref()),Optional.empty());
        equal(Set.of("Archfey Spells","Steps of the Fey"),names(c,plan.declaredFeatureRefs()));
        equal(Set.of("Misty Escape"),namesAt(c,archfey.declaredFeaturesByLevel(),6));
        for(DefinitionRef r : plan.declaredFeatureRefs()) equal(CharacterCatalog.Source.PHB_2024,c.sourceOf(r));
        reject(() -> baseline(campaign).require(archfey.ref(),SubclassDefinition.class));
    }
    public static void repeatedFeatMilestonesAndActionSurgeKeepStableIdentities() {
        CharacterCatalog c = full(campaign(RuleMode.STRICT_DND));
        ClassDefinition fighter = named(c,ClassDefinition.class,"Fighter");
        var schedule = fighter.declaredFeaturesByLevel();
        equal(Set.of("Ability Score Improvement"),namesAt(c,schedule,4));
        equal(schedule.get(4),schedule.get(6));
        equal(schedule.get(4),schedule.get(14));
        equal(Set.of("Action Surge","Tactical Mind"),namesAt(c,schedule,2));
        equal(Set.of("Action Surge","Indomitable"),namesAt(c,schedule,17));
        DefinitionRef surge = schedule.get(2).stream().filter(r -> c.require(r,FeatureDefinition.class).name().equals("Action Surge")).findFirst().orElseThrow();
        equal(true,schedule.get(17).contains(surge));
    }
    public static void featSelectionIsExplicitNotInferredFromCustomName() {
        Campaign campaign = campaign(RuleMode.CUSTOM_DND);
        FeatureDefinition imitation = new FeatureDefinition(ref(),"Ability Score Improvement",FeatureKind.CLASS_FEATURE);
        FeatureDefinition chosen = new FeatureDefinition(ref(),"Astral Training",FeatureKind.CLASS_FEATURE,FeatureSelection.ELIGIBLE_FEAT);
        ClassDefinition custom = new ClassDefinition(ref(),"Astral Knight",10,20,0,List.of(Map.of()),
                Set.of(),0,Set.of(),Map.of(2,Set.of(imitation.ref(),chosen.ref())));
        CharacterCatalog c = CharacterCatalog.resolve(campaign,Optional.of(approved(campaign,custom,imitation,chosen)));
        ClassAdvancement.Plan plan = ClassAdvancement.plan(campaign,c,player(campaign,1,300),ClassLevels.start(c,custom.ref(),Optional.empty()),
                custom.ref(),Optional.empty(),Optional.empty());
        equal(Set.of(chosen.ref()),plan.featureChoices().keySet());
        equal(FeatureSelection.ELIGIBLE_FEAT,plan.featureChoices().get(chosen.ref()));
        ClassDefinition fighter = named(c,ClassDefinition.class,"Fighter");
        for(DefinitionRef r : fighter.declaredFeaturesByLevel().get(4)) equal(FeatureSelection.ELIGIBLE_FEAT,c.require(r,FeatureDefinition.class).selection());
        for(DefinitionRef r : fighter.declaredFeaturesByLevel().get(19)) equal(FeatureSelection.EPIC_BOON_OR_ELIGIBLE_FEAT,c.require(r,FeatureDefinition.class).selection());
        reject(() -> new FeatureDefinition(ref(),"Invalid",FeatureKind.ORIGIN_FEAT,FeatureSelection.EPIC_BOON_OR_ELIGIBLE_FEAT));
    }
    public static void main(String[] args) {
        List<Runnable> tests = List.of(CharacterProgressionChecks::allTwelveClassesHaveCorrectDistinctCapstoneOrFinalSubclassLevel,
                CharacterProgressionChecks::allOfficialSubclassSchedulesUseTheirOwnClassMilestones,
                CharacterProgressionChecks::fighterLevelFivePlanUnlocksOnlyThatLevelsFeatures,
                CharacterProgressionChecks::multiclassWarlockSubclassGrantsOnlyItsFeatures,
                CharacterProgressionChecks::repeatedFeatMilestonesAndActionSurgeKeepStableIdentities,
                CharacterProgressionChecks::featSelectionIsExplicitNotInferredFromCustomName);
        for(Runnable test:tests) test.run();
        System.out.println("CharacterProgressionChecks: "+tests.size()+"/"+tests.size()+" passed");
    }
}
