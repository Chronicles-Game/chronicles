package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.CharacterCreation.*;
import dev.chronicles.engine.domain.rules.*;
import dev.chronicles.engine.domain.dice.*;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;

public final class CharacterCreationChecks {
    static <T extends CharacterDefinition> DefinitionRef id(CharacterCatalog c,Class<T> t,String n) {
        return named(c,t,n).ref();
    }
    static Draft criminal(CharacterCatalog c, Map<Ability,Integer> increases, List<DefinitionRef> skills,
                          List<DefinitionRef> languages) {
        return new Draft(id(c,ClassDefinition.class,"Fighter"),Optional.empty(),
                id(c,SpeciesDefinition.class,"Human"),Size.MEDIUM,id(c,BackgroundDefinition.class,"Criminal"),
                AbilityMethod.STANDARD_ARRAY,new AbilityScores(15,14,13,12,10,8),
                increases,skills,languages);
    }
    static List<DefinitionRef> classSkills(CharacterCatalog c) {
        return List.of(id(c,SkillDefinition.class,"Athletics"),id(c,SkillDefinition.class,"Perception"));
    }
    static List<DefinitionRef> languages(CharacterCatalog c) {
        return List.of(id(c,LanguageDefinition.class,"Elvish"),id(c,LanguageDefinition.class,"Dwarvish"));
    }
    static Map<Ability,Integer> increases() { return Map.of(Ability.CONSTITUTION,2,Ability.DEXTERITY,1); }
    public static void strictCreationCalculatesBackgroundBonusesAndBaseStatistics() {
        Campaign campaign = campaign(RuleMode.STRICT_DND);
        CharacterCatalog c = baseline(campaign);
        Preview p = CharacterCreation.preview(campaign,c,criminal(c,increases(),classSkills(c),languages(c)),
                List.of(),Optional.empty());
        equal(new AbilityScores(15,15,15,12,10,8),p.abilities());
        equal(12,p.baseStartingHp());
        equal(2,p.proficiencyBonus());
        equal(30,p.baseSpeedFeet());
        equal(Set.of(Ability.STRENGTH,Ability.CONSTITUTION),p.savingThrowProficiencies());
        equal(4,p.skills().ranks().size());
        equal(ProficiencyRank.PROFICIENT,p.skills().ranks().get(id(c,SkillDefinition.class,"Stealth")));
        equal(false,p.skills().ranks().containsKey(id(c,SkillDefinition.class,"Persuasion")));
        equal(3,p.languages().size());
        equal(true,p.languages().contains(id(c,LanguageDefinition.class,"Common")));
        equal(true,p.declaredFeatureRefs().contains(id(c,FeatureDefinition.class,"Alert")));
        equal(true,p.declaredFeatureRefs().contains(id(c,FeatureDefinition.class,"Second Wind")));
    }
    public static void strictCreationRejectsInventedBonusesSkillsAndLanguages() {
        Campaign campaign = campaign(RuleMode.STRICT_DND);
        CharacterCatalog c = baseline(campaign);
        reject(() -> CharacterCreation.preview(campaign,c,criminal(c,Map.of(Ability.CHARISMA,2,Ability.DEXTERITY,1),
                classSkills(c),languages(c)),List.of(),Optional.empty()));
        reject(() -> CharacterCreation.preview(campaign,c,criminal(c,Map.of(Ability.DEXTERITY,3),
                classSkills(c),languages(c)),List.of(),Optional.empty()));
        reject(() -> CharacterCreation.preview(campaign,c,criminal(c,increases(),
                List.of(id(c,SkillDefinition.class,"Stealth"),id(c,SkillDefinition.class,"Perception")),languages(c)),List.of(),Optional.empty()));
        reject(() -> CharacterCreation.preview(campaign,c,criminal(c,increases(),
                List.of(id(c,SkillDefinition.class,"Athletics")),languages(c)),List.of(),Optional.empty()));
        reject(() -> CharacterCreation.preview(campaign,c,criminal(c,increases(),classSkills(c),
                List.of(id(c,LanguageDefinition.class,"Infernal"),id(c,LanguageDefinition.class,"Elvish"))),List.of(),Optional.empty()));
        reject(() -> CharacterCreation.preview(campaign,c,criminal(c,increases(),classSkills(c),
                List.of(id(c,LanguageDefinition.class,"Common"),id(c,LanguageDefinition.class,"Elvish"))),List.of(),Optional.empty()));
        reject(() -> CharacterCreation.preview(campaign,c,criminal(c,increases(),classSkills(c),
                List.of(languages(c).getFirst(),languages(c).getFirst())),List.of(),Optional.empty()));
    }
    public static void previewRejectsWrongCampaignAndInvalidArrayAndEarlySubclass() {
        Campaign campaign = campaign(RuleMode.STRICT_DND);
        CharacterCatalog c = baseline(campaign);
        Draft d = criminal(c,increases(),classSkills(c),languages(c));
        reject(() -> CharacterCreation.preview(campaign(RuleMode.STRICT_DND),c,d,List.of(),Optional.empty()));
        Draft invalid = new Draft(d.characterClass(),d.subclass(),d.species(),d.size(),d.background(),
                d.abilityMethod(),new AbilityScores(18,18,18,18,18,18),d.abilityIncreases(),d.classSkills(),d.additionalLanguages());
        reject(() -> CharacterCreation.preview(campaign,c,invalid,List.of(),Optional.empty()));
        Draft early = new Draft(d.characterClass(),Optional.of(id(c,SubclassDefinition.class,"Champion")),
                d.species(),d.size(),d.background(),d.abilityMethod(),d.baseAbilities(),d.abilityIncreases(),d.classSkills(),d.additionalLanguages());
        reject(() -> CharacterCreation.preview(campaign,c,early,List.of(),Optional.empty()));
    }
    public static void approvedCustomClassSpeciesBackgroundSkillAndLanguageUseSameEngine() {
        Campaign campaign = campaign(RuleMode.CUSTOM_DND);
        CharacterCatalog baseline = baseline(campaign);
        SkillDefinition astralSkill = new SkillDefinition(ref(),"Astral Navigation",Ability.INTELLIGENCE);
        LanguageDefinition moon = new LanguageDefinition(ref(),"Moon Speech",true);
        FeatureDefinition trait = new FeatureDefinition(ref(),"Moon Vision",FeatureKind.SPECIES_TRAIT);
        FeatureDefinition feature = new FeatureDefinition(ref(),"Astral Guard",FeatureKind.CLASS_FEATURE);
        SpeciesDefinition species = new SpeciesDefinition(ref(),"Moonkin",Set.of(Size.LARGE),40,Set.of(trait.ref()));
        ClassDefinition cls = new ClassDefinition(ref(),"Astral Knight",14,30,0,
                List.of(Map.of(Ability.INTELLIGENCE,14)),Set.of(Ability.INTELLIGENCE),1,Set.of(astralSkill.ref()),
                Map.of(1,Set.of(feature.ref())));
        BackgroundDefinition bg = new BackgroundDefinition(ref(),"Navigator",Set.of(Ability.INTELLIGENCE,Ability.CONSTITUTION),
                List.of(List.of(1,3)),20,Set.of(id(baseline,SkillDefinition.class,"History")),Set.of());
        CharacterCatalog custom = CharacterCatalog.resolve(campaign,Optional.of(approved(campaign,astralSkill,moon,trait,feature,species,cls,bg)));
        Draft d = new Draft(cls.ref(),Optional.empty(),species.ref(),Size.LARGE,bg.ref(),
                AbilityMethod.STANDARD_ARRAY,new AbilityScores(8,10,14,15,13,12),
                Map.of(Ability.INTELLIGENCE,3,Ability.CONSTITUTION,1),List.of(astralSkill.ref()),
                List.of(moon.ref(),id(custom,LanguageDefinition.class,"Elvish")));
        Preview p = CharacterCreation.preview(campaign,custom,d,List.of(),Optional.empty());
        equal(new AbilityScores(8,10,15,18,13,12),p.abilities());
        equal(16,p.baseStartingHp());
        equal(40,p.baseSpeedFeet());
        equal(ProficiencyRank.PROFICIENT,p.skills().ranks().get(astralSkill.ref()));
        equal(true,p.languages().contains(moon.ref()));
        equal(Set.of(trait.ref(),feature.ref()),p.declaredFeatureRefs());
        reject(() -> CharacterCreation.preview(campaign,baseline,d,List.of(),Optional.empty()));
    }
    public static void pointBuyAndRolledCreationUseExistingGenerationRules() {
        Campaign campaign = campaign(RuleMode.STRICT_DND);
        CharacterCatalog c = baseline(campaign);
        Draft d = criminal(c,increases(),classSkills(c),languages(c));
        Draft pointBuy = new Draft(d.characterClass(),d.subclass(),d.species(),d.size(),d.background(),
                AbilityMethod.POINT_BUY,new AbilityScores(15,15,15,8,8,8),d.abilityIncreases(),d.classSkills(),d.additionalLanguages());
        equal(new AbilityScores(15,16,17,8,8,8),CharacterCreation.preview(campaign,c,pointBuy,List.of(),Optional.empty()).abilities());
        int[] faces = {6,6,6,1, 5,5,5,1, 4,4,4,1, 3,3,3,1, 2,2,2,1, 1,1,1,1};
        int[] cursor = {0};
        List<RollResult> rolls = AbilityGeneration.rollScores(new DiceService(sides -> faces[cursor[0]++]));
        Draft rolled = new Draft(d.characterClass(),d.subclass(),d.species(),d.size(),d.background(),
                AbilityMethod.ROLLED,new AbilityScores(15,12,18,9,6,3),d.abilityIncreases(),d.classSkills(),d.additionalLanguages());
        equal(new AbilityScores(15,13,20,9,6,3),CharacterCreation.preview(campaign,c,rolled,rolls,Optional.empty()).abilities());
        reject(() -> CharacterCreation.preview(campaign,c,rolled,List.of(),Optional.empty()));
        reject(() -> CharacterCreation.preview(campaign,c,pointBuy,rolls,Optional.empty()));
        Draft threeOnes = criminal(c,Map.of(Ability.CONSTITUTION,1,Ability.DEXTERITY,1,Ability.INTELLIGENCE,1),classSkills(c),languages(c));
        equal(new AbilityScores(15,15,14,13,10,8),CharacterCreation.preview(campaign,c,threeOnes,List.of(),Optional.empty()).abilities());
    }
    public static void customSubclassChoiceAndPinnedProgressionAreValidated() {
        DefinitionRef progressionRef = ref();
        Campaign campaign = new Campaign(UUID.randomUUID(),"Extended",new CampaignSettings(
                new RuleSetRef("custom-astral","1",RuleMode.CUSTOM_DND),25,Optional.of(progressionRef)),GameMode.EXPLORATION);
        List<ProgressionStep> steps = new ArrayList<>();
        for (int level=1;level<=25;level++) steps.add(new ProgressionStep(level,100L*(level-1),3));
        CustomProgression progression = new CustomProgression(progressionRef,steps);
        ClassDefinition cls = new ClassDefinition(ref(),"Astral Knight",12,25,1,List.of(Map.of()),
                Set.of(),0,Set.of(),Map.of());
        FeatureDefinition feature = new FeatureDefinition(ref(),"Star Ward",FeatureKind.SUBCLASS_FEATURE);
        SubclassDefinition sub = new SubclassDefinition(ref(),"Star Guardian",cls.ref(),Map.of(1,Set.of(feature.ref())));
        CharacterCatalog c = CharacterCatalog.resolve(campaign,Optional.of(approved(campaign,cls,feature,sub)));
        Draft d = criminal(c,increases(),classSkills(c),languages(c));
        Draft custom = new Draft(cls.ref(),Optional.of(sub.ref()),d.species(),d.size(),d.background(),
                d.abilityMethod(),d.baseAbilities(),d.abilityIncreases(),List.of(),d.additionalLanguages());
        Preview p = CharacterCreation.preview(campaign,c,custom,List.of(),Optional.of(progression));
        equal(3,p.proficiencyBonus());
        equal(14,p.baseStartingHp());
        equal(true,p.declaredFeatureRefs().contains(feature.ref()));
        reject(() -> CharacterCreation.preview(campaign,c,custom,List.of(),Optional.empty()));
        Draft missing = new Draft(cls.ref(),Optional.empty(),d.species(),d.size(),d.background(),
                d.abilityMethod(),d.baseAbilities(),d.abilityIncreases(),List.of(),d.additionalLanguages());
        reject(() -> CharacterCreation.preview(campaign,c,missing,List.of(),Optional.of(progression)));
        Draft wrongSize = new Draft(cls.ref(),Optional.of(sub.ref()),d.species(),Size.LARGE,d.background(),
                d.abilityMethod(),d.baseAbilities(),d.abilityIncreases(),List.of(),d.additionalLanguages());
        reject(() -> CharacterCreation.preview(campaign,c,wrongSize,List.of(),Optional.of(progression)));
    }
    public static void main(String[] args) {
        List<Runnable> checks=List.of(CharacterCreationChecks::strictCreationCalculatesBackgroundBonusesAndBaseStatistics,
                CharacterCreationChecks::strictCreationRejectsInventedBonusesSkillsAndLanguages,
                CharacterCreationChecks::previewRejectsWrongCampaignAndInvalidArrayAndEarlySubclass,
                CharacterCreationChecks::approvedCustomClassSpeciesBackgroundSkillAndLanguageUseSameEngine,
                CharacterCreationChecks::pointBuyAndRolledCreationUseExistingGenerationRules,
                CharacterCreationChecks::customSubclassChoiceAndPinnedProgressionAreValidated);
        for(Runnable check:checks) check.run();
        System.out.println("CharacterCreationChecks: "+checks.size()+"/"+checks.size()+" passed");
    }
}
