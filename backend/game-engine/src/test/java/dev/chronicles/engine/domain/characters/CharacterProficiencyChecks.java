package dev.chronicles.engine.domain.characters;

import java.util.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.TrainingProfile.*;
import dev.chronicles.engine.domain.characters.ProficiencyState.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.rules.RuleMode;
import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.characters.CharacterCreation.*;
import static dev.chronicles.engine.domain.characters.ProficiencyRank.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;

public final class CharacterProficiencyChecks {
    private static DefinitionRef id(String category,String name) { return SrdCharacterCatalog.ref(category,name); }
    private static DefinitionRef skill(String name) { return id("skill",name); }
    private static DefinitionRef training(String name) { return id("training",name); }
    private static DefinitionRef cls(String name) { return id("class",name); }
    private static Source source(Phase phase,DefinitionRef owner) { return new Source(phase,owner,Optional.empty()); }
    public static void overlappingSourcesDoNotStack() {
        var cat = baseline(campaign(RuleMode.STRICT_DND));
        var target = skill("Stealth");
        var a = source(Phase.CLASS_START,cls("Rogue"));
        var b = source(Phase.BACKGROUND,id("background","Criminal"));
        var state = ProficiencyState.empty().withGrants(cat,List.of(
                new Grant(target,ProficiencyRank.PROFICIENT,a),new Grant(target,ProficiencyRank.PROFICIENT,b)));
        equal(2,state.grants().size()); equal(2,state.rank(cat,target).contribution(2));
        equal(ProficiencyRank.PROFICIENT,state.withoutSource(cat,a).rank(cat,target));
        reject(() -> state.withGrants(cat,List.of(new Grant(target,ProficiencyRank.PROFICIENT,a))));
    }
    public static void expertiseRequiresTrainingAndCannotMultiplyAgain() {
        var cat = baseline(campaign(RuleMode.STRICT_DND));
        var target = skill("Stealth");
        var a = source(Phase.CLASS_START,cls("Rogue"));
        var b = source(Phase.FEATURE,id("feature","class:Rogue:Expertise"));
        reject(() -> ProficiencyState.empty().withGrants(cat,List.of(new Grant(target,ProficiencyRank.EXPERTISE,b))));
        var state = ProficiencyState.empty().withGrants(cat,List.of(new Grant(target,ProficiencyRank.PROFICIENT,a),
                new Grant(target,ProficiencyRank.EXPERTISE,b)));
        equal(6,state.rank(cat,target).contribution(3));
        reject(() -> state.withoutSource(cat,a));
    }
    public static void everyOfficialClassAndBackgroundHasProfile() {
        var c = campaign(RuleMode.STRICT_DND);
        var cat = CharacterCatalog.resolve(c,CharacterCatalog.OfficialProfile.PHB_2024,Optional.empty());
        for (var def : cat.definitions(ClassDefinition.class)) {
            equal(true,cat.trainingProfile(def.ref(),Phase.CLASS_START).isPresent());
            equal(true,cat.trainingProfile(def.ref(),Phase.MULTICLASS).isPresent());
        }
        for (var def : cat.definitions(BackgroundDefinition.class)) equal(true,cat.trainingProfile(def.ref(),Phase.BACKGROUND).isPresent());
    }
    public static void multiclassFighterDoesNotReceiveHeavyArmorOrSavingThrows() {
        var cat = baseline(campaign(RuleMode.STRICT_DND));
        var ledger = ProficiencySystem.multiclass(cat,cls("Fighter"),ProficiencyState.empty(),Map.of());
        equal(ProficiencyRank.PROFICIENT,ledger.rank(cat,training("Medium armor")));
        equal(ProficiencyRank.PROFICIENT,ledger.rank(cat,training("Longsword")));
        equal(ProficiencyRank.NONE,ledger.rank(cat,training("Heavy armor")));
        equal(ProficiencyRank.NONE,ledger.rank(cat,OfficialTrainingCatalog.savingThrowRef(Ability.STRENGTH)));
    }
    public static void martialWeaponGroupsAreDistinct() {
        var cat = baseline(campaign(RuleMode.STRICT_DND));
        var ledger = ProficiencyState.empty().withGrants(cat,List.of(new Grant(training("Martial Light weapons"),
                ProficiencyRank.PROFICIENT,source(Phase.CLASS_START,cls("Monk")))));
        equal(ProficiencyRank.PROFICIENT,ledger.rank(cat,training("Shortsword")));
        equal(ProficiencyRank.NONE,ledger.rank(cat,training("Rapier")));
        equal(ProficiencyRank.NONE,ledger.rank(cat,training("Longsword")));
    }
    public static void bardRequiresExactMulticlassChoices() {
        var cat = baseline(campaign(RuleMode.STRICT_DND));
        var profile = cat.trainingProfile(cls("Bard"),Phase.MULTICLASS).orElseThrow();
        var skillGroup = profile.choices().get(0).ref(); var toolGroup = profile.choices().get(1).ref();
        reject(() -> ProficiencySystem.multiclass(cat,cls("Bard"),ProficiencyState.empty(),Map.of()));
        reject(() -> ProficiencySystem.multiclass(cat,cls("Bard"),ProficiencyState.empty(),
                Map.of(skillGroup,List.of(skill("Stealth")),toolGroup,List.of(training("Thieves' Tools")))));
        var ledger = ProficiencySystem.multiclass(cat,cls("Bard"),ProficiencyState.empty(),
                Map.of(skillGroup,List.of(skill("Stealth")),toolGroup,List.of(training("Lute"))));
        equal(ProficiencyRank.PROFICIENT,ledger.rank(cat,skill("Stealth")));
        equal(ProficiencyRank.PROFICIENT,ledger.rank(cat,training("Lute")));
    }
    public static void approvedCustomGroupsAreDynamic() {
        var c = campaign(RuleMode.CUSTOM_DND);
        var weapon = new TrainingDefinition(ref(),"Custom blade",TrainingDefinition.Kind.WEAPON,Set.of(training("Martial weapons")));
        var cat = CharacterCatalog.resolve(c,Optional.of(approved(c,weapon)));
        var ledger = ProficiencySystem.multiclass(cat,cls("Fighter"),ProficiencyState.empty(),Map.of());
        equal(ProficiencyRank.PROFICIENT,ledger.rank(cat,weapon.ref()));
        var strict = campaign(RuleMode.STRICT_DND);
        reject(() -> baseline(strict).require(weapon.ref(),TrainingDefinition.class));
    }
    private static DefinitionRef group(ProficiencySystem.CreationPreview preview,String feature) {
        return preview.requests().stream().filter(r -> r.source().owner().equals(id("feature",feature)))
                .findFirst().orElseThrow().profile().choices().getFirst().ref();
    }
    private static CharacterState restore(Campaign campaign,CharacterCatalog cat,ClassLevels allocation,
                                          ProficiencyState training,long xp) {
        var scores = new AbilityScores(14,14,14,14,14,14);
        var player = new PlayerCharacter(UUID.randomUUID(),campaign.id(),"Test",scores,new HitPoints(24,12,0),
                new CharacterProgression(allocation.totalLevel(),xp),new Inventory(campaign.id(),List.of()));
        var pools = CharacterCapacity.managedResources(campaign,cat,allocation,scores).entrySet().stream()
                .map(e -> new ResourcePoolSnapshot(e.getKey(),e.getValue(),e.getValue())).toList();
        return CharacterState.restore(campaign,new CharacterRuntimeSnapshot(player,pools,Optional.of(allocation),
                List.of(),training),Optional.empty(),cat);
    }
    public static void creationValidatesHumanSkillAndSourceSpecificTraining() {
        var c = campaign(RuleMode.STRICT_DND); var cat = baseline(c);
        var draft = CharacterCreationChecks.criminal(cat,CharacterCreationChecks.increases(),
                CharacterCreationChecks.classSkills(cat),CharacterCreationChecks.languages(cat));
        var preview = ProficiencySystem.previewCreation(c,cat,draft,List.of(),Optional.empty());
        var choice = group(preview,"species:Human:Skillful");
        reject(() -> ProficiencySystem.creation(c,cat,draft,List.of(),Optional.empty(),Map.of()));
        reject(() -> ProficiencySystem.creation(c,cat,draft,List.of(),Optional.empty(),Map.of(choice,List.of(skill("Stealth")))));
        var ledger = ProficiencySystem.creation(c,cat,draft,List.of(),Optional.empty(),Map.of(choice,List.of(skill("Persuasion"))));
        equal(PROFICIENT,ledger.rank(cat,training("Heavy armor")));
        equal(PROFICIENT,ledger.rank(cat,training("Thieves' Tools")));
        equal(true,ledger.savingThrow(cat,Ability.STRENGTH)); equal(false,ledger.savingThrow(cat,Ability.WISDOM));
        equal(5,ledger.skills(cat).ranks().size()); equal(true,ledger.knowsLanguage(cat,id("language","Common")));
        equal(Phase.BACKGROUND,ledger.grants().stream().filter(g -> g.target().equals(skill("Stealth"))).findFirst().orElseThrow().source().phase());
        equal(new ToolSkillTraining(PROFICIENT,true),ledger.toolSkillTraining(cat,skill("Sleight of Hand"),training("Thieves' Tools")));
    }
    public static void rogueCreationAndAdvancementRequireExpertiseChoices() {
        var c = campaign(RuleMode.STRICT_DND); var cat = baseline(c);
        var draft = new Draft(cls("Rogue"),Optional.empty(),id("species","Dwarf"),Size.MEDIUM,id("background","Criminal"),
                AbilityMethod.STANDARD_ARRAY,new AbilityScores(15,14,13,12,10,8),CharacterCreationChecks.increases(),
                List.of(skill("Acrobatics"),skill("Athletics"),skill("Deception"),skill("Persuasion")),CharacterCreationChecks.languages(cat));
        var preview = ProficiencySystem.previewCreation(c,cat,draft,List.of(),Optional.empty());
        var expertise = group(preview,"class:Rogue:Expertise"); var language = group(preview,"class:Rogue:Thieves' Cant");
        var initialChoices = Map.of(expertise,List.of(skill("Stealth"),skill("Deception")),language,List.of(id("language","Goblin")));
        var ledger = ProficiencySystem.creation(c,cat,draft,List.of(),Optional.empty(),initialChoices);
        equal(EXPERTISE,ledger.rank(cat,skill("Stealth")));
        equal(true,ledger.knowsLanguage(cat,id("language","Thieves' Cant")));
        var allocation = new ClassLevels(List.of(new ClassLevels.Entry(cls("Rogue"),5,Optional.of(id("subclass","Rogue:Thief")))));
        var state = restore(c,cat,allocation,ledger,14000);
        var before = state.runtimeSnapshot();
        equal(List.of(),state.previewAdvancement(cls("Rogue"),Optional.empty()).blockers());
        reject(() -> state.advance(5,cls("Rogue"),Optional.empty(),Map.of()));
        reject(() -> state.advance(5,cls("Rogue"),Optional.empty(),Map.of(),Map.of(expertise,List.of(skill("Stealth"),skill("Athletics")))));
        reject(() -> state.advance(5,cls("Rogue"),Optional.empty(),Map.of(),Map.of(expertise,List.of(skill("Arcana"),skill("Athletics")))));
        equal(before,state.runtimeSnapshot());
        state.advance(5,cls("Rogue"),Optional.empty(),Map.of(),Map.of(expertise,List.of(skill("Athletics"),skill("Persuasion"))));
        equal(6,state.level()); equal(EXPERTISE,state.proficiencies().rank(cat,skill("Athletics")));
        equal(4L,state.proficiencies().skills(cat).ranks().values().stream().filter(EXPERTISE::equals).count());
        var saved = state.runtimeSnapshot();
        equal(saved,CharacterState.restore(c,saved,Optional.empty(),cat).runtimeSnapshot());
    }
    public static void monkMulticlassCommitsWithoutStartingTraining() {
        var c = campaign(RuleMode.STRICT_DND); var cat = baseline(c);
        var draft = CharacterCreationChecks.criminal(cat,CharacterCreationChecks.increases(),
                CharacterCreationChecks.classSkills(cat),CharacterCreationChecks.languages(cat));
        var preview = ProficiencySystem.previewCreation(c,cat,draft,List.of(),Optional.empty());
        var ledger = ProficiencySystem.creation(c,cat,draft,List.of(),Optional.empty(),
                Map.of(group(preview,"species:Human:Skillful"),List.of(skill("Persuasion"))));
        var allocation = new ClassLevels(List.of(new ClassLevels.Entry(cls("Fighter"),1,Optional.empty())));
        var state = restore(c,cat,allocation,ledger,300);
        equal(List.of(),state.previewAdvancement(cls("Monk"),Optional.empty()).blockers());
        state.advance(1,cls("Monk"),Optional.empty(),Map.of());
        equal(2,state.level()); equal(ledger,state.proficiencies());
        equal(false,state.proficiencies().savingThrow(cat,Ability.DEXTERITY));
        equal(2,state.classLevels().orElseThrow().entries().size());
    }
    public static void forgedStartingClassSourceRejectedOnRestore() {
        var c = campaign(RuleMode.STRICT_DND); var cat = baseline(c);
        var ledger = ProficiencyState.empty().withGrants(cat,List.of(new Grant(training("Heavy armor"),PROFICIENT,
                source(Phase.CLASS_START,cls("Fighter")))));
        var allocation = new ClassLevels(List.of(new ClassLevels.Entry(cls("Rogue"),1,Optional.empty())));
        reject(() -> restore(c,cat,allocation,ledger,300));
    }
    public static void customMulticlassUsesApprovedProfileAndAtomicChoices() {
        var c = campaign(RuleMode.CUSTOM_DND);
        var customSkill = new SkillDefinition(ref(),"Astral Navigation",Ability.INTELLIGENCE);
        var customClass = new ClassDefinition(ref(),"Navigator",8,1,0,List.of(Map.of()),Set.of(),0,Set.of(),Map.of(),
                Optional.of(new ClassNumericProgression(1,List.of(new ClassNumericProgression.Row(1,Map.of(),Map.of(),
                        Optional.empty(),Set.of(),true)))));
        var group = new Choice(ref(),PROFICIENT,1,Options.EXPLICIT,Set.of(customSkill.ref()));
        var profile = new TrainingProfile(ref(),"Navigator multiclass",customClass.ref(),Phase.MULTICLASS,Map.of(),List.of(group));
        var cat = CharacterCatalog.resolve(c,Optional.of(approved(c,customSkill,customClass,profile)));
        var draft = CharacterCreationChecks.criminal(cat,CharacterCreationChecks.increases(),
                CharacterCreationChecks.classSkills(cat),CharacterCreationChecks.languages(cat));
        var preview = ProficiencySystem.previewCreation(c,cat,draft,List.of(),Optional.empty());
        var ledger = ProficiencySystem.creation(c,cat,draft,List.of(),Optional.empty(),
                Map.of(group(preview,"species:Human:Skillful"),List.of(skill("Persuasion"))));
        var allocation = new ClassLevels(List.of(new ClassLevels.Entry(cls("Fighter"),1,Optional.empty())));
        var state = restore(c,cat,allocation,ledger,300);
        equal(List.of(),state.previewAdvancement(customClass.ref(),Optional.empty()).blockers());
        var original = state.runtimeSnapshot();
        reject(() -> state.advance(1,customClass.ref(),Optional.empty(),Map.of()));
        equal(original,state.runtimeSnapshot());
        state.advance(1,customClass.ref(),Optional.empty(),Map.of(),Map.of(group.ref(),List.of(customSkill.ref())));
        equal(PROFICIENT,state.proficiencies().rank(cat,customSkill.ref()));
        equal(2,state.level());
        equal(state.runtimeSnapshot(),CharacterState.restore(c,state.runtimeSnapshot(),Optional.empty(),cat).runtimeSnapshot());
        var duplicate = new TrainingProfile(ref(),"Duplicate",customClass.ref(),Phase.MULTICLASS,Map.of(),List.of());
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,customSkill,customClass,profile,duplicate))));
        var invalid = new TrainingDefinition(ref(),"Wrong group",TrainingDefinition.Kind.TOOL,Set.of(training("Martial weapons")));
        reject(() -> CharacterCatalog.resolve(c,Optional.of(approved(c,invalid))));
    }
    public static void main(String[] args) {
        overlappingSourcesDoNotStack(); expertiseRequiresTrainingAndCannotMultiplyAgain();
        everyOfficialClassAndBackgroundHasProfile(); multiclassFighterDoesNotReceiveHeavyArmorOrSavingThrows();
        martialWeaponGroupsAreDistinct(); bardRequiresExactMulticlassChoices(); approvedCustomGroupsAreDynamic();
        creationValidatesHumanSkillAndSourceSpecificTraining(); rogueCreationAndAdvancementRequireExpertiseChoices();
        monkMulticlassCommitsWithoutStartingTraining(); forgedStartingClassSourceRejectedOnRestore();
        customMulticlassUsesApprovedProfileAndAtomicChoices();
        System.out.println("CharacterProficiencyChecks: 12/12 passed");
    }
}
