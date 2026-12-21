package dev.chronicles.engine.domain.characters;

import java.util.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.TrainingDefinition.Kind;
import dev.chronicles.engine.domain.characters.TrainingProfile.*;
import static dev.chronicles.engine.domain.characters.ProficiencyRank.*;

/** 2024 training identities and acquisition tables. Item statistics are outside this catalog. */
public final class OfficialTrainingCatalog {
    private OfficialTrainingCatalog() {}
    private static DefinitionRef id(String type,String name) { return SrdCharacterCatalog.ref(type,name); }
    private static DefinitionRef t(String name) { return id("training",name); }
    public static DefinitionRef savingThrowRef(Ability ability) { return t("Saving throw: "+ability.name()); }
    private static final String SIMPLE="Simple weapons",MARTIAL="Martial weapons",LIGHT_MARTIAL="Martial Light weapons",
            FINESSE_LIGHT="Martial Light or Finesse weapons",LIGHT="Light armor",MEDIUM="Medium armor",
            HEAVY="Heavy armor",SHIELDS="Shields",ARTISAN="Artisan tools",MUSIC="Musical instruments",GAMES="Gaming sets";
    private static final String THIEVES="Thieves' Tools";

    static List<CharacterDefinition> srd(List<CharacterDefinition> existing) {
        List<CharacterDefinition> data = new ArrayList<>();
        for (Ability ability : Ability.values()) data.add(new TrainingDefinition(savingThrowRef(ability),
                "Saving throw: "+ability.name(),Kind.SAVING_THROW,Set.of()));
        for (String group : List.of(SIMPLE,MARTIAL,LIGHT_MARTIAL,FINESSE_LIGHT))
            data.add(new TrainingDefinition(t(group),group,Kind.WEAPON_GROUP,Set.of()));
        for (String group : List.of(ARTISAN,MUSIC,GAMES))
            data.add(new TrainingDefinition(t(group),group,Kind.TOOL_GROUP,Set.of()));
        for (String armor : List.of(LIGHT,MEDIUM,HEAVY,SHIELDS))
            data.add(new TrainingDefinition(t(armor),armor,Kind.ARMOR,Set.of()));
        members(data,Kind.WEAPON,Set.of(t(SIMPLE)),"Club","Dagger","Greatclub","Handaxe","Javelin","Light Hammer","Mace",
                "Quarterstaff","Sickle","Spear","Dart","Light Crossbow","Shortbow","Sling");
        members(data,Kind.WEAPON,Set.of(t(MARTIAL)),"Battleaxe","Flail","Glaive","Greataxe","Greatsword","Halberd","Lance",
                "Longsword","Maul","Morningstar","Pike","Trident","Warhammer","War Pick","Blowgun","Heavy Crossbow","Longbow","Musket","Pistol");
        members(data,Kind.WEAPON,Set.of(t(MARTIAL),t(LIGHT_MARTIAL),t(FINESSE_LIGHT)),"Scimitar","Shortsword","Hand Crossbow");
        members(data,Kind.WEAPON,Set.of(t(MARTIAL),t(FINESSE_LIGHT)),"Rapier","Whip");
        members(data,Kind.TOOL,Set.of(t(ARTISAN)),"Alchemist's Supplies","Brewer's Supplies","Calligrapher's Supplies",
                "Carpenter's Tools","Cartographer's Tools","Cobbler's Tools","Cook's Utensils","Glassblower's Tools",
                "Jeweler's Tools","Leatherworker's Tools","Mason's Tools","Painter's Supplies","Potter's Tools",
                "Smith's Tools","Tinker's Tools","Weaver's Tools","Woodcarver's Tools");
        members(data,Kind.TOOL,Set.of(t(MUSIC)),"Bagpipes","Drum","Dulcimer","Flute","Horn","Lute","Lyre","Pan Flute","Shawm","Viol");
        members(data,Kind.TOOL,Set.of(t(GAMES)),"Dice","Dragonchess","Playing Cards","Three-Dragon Ante");
        members(data,Kind.TOOL,Set.of(),"Disguise Kit","Forgery Kit","Herbalism Kit","Navigator's Tools","Poisoner's Kit",THIEVES);
        for (var definition : existing) {
            if (definition instanceof ClassDefinition c) {
                var owner=c.ref();
                List<String> start = switch(c.name()) {
                    case "Barbarian","Ranger" -> List.of(SIMPLE,MARTIAL,LIGHT,MEDIUM,SHIELDS);
                    case "Bard","Warlock" -> List.of(SIMPLE,LIGHT);
                    case "Cleric" -> List.of(SIMPLE,LIGHT,MEDIUM,SHIELDS);
                    case "Druid" -> List.of(SIMPLE,LIGHT,SHIELDS,"Herbalism Kit");
                    case "Fighter","Paladin" -> List.of(SIMPLE,MARTIAL,LIGHT,MEDIUM,HEAVY,SHIELDS);
                    case "Monk" -> List.of(SIMPLE,LIGHT_MARTIAL);
                    case "Rogue" -> List.of(SIMPLE,FINESSE_LIGHT,LIGHT,THIEVES);
                    case "Sorcerer","Wizard" -> List.of(SIMPLE);
                    default -> throw new IllegalArgumentException("Unknown official class");
                };
                List<String> multi = switch(c.name()) {
                    case "Barbarian" -> List.of(MARTIAL,SHIELDS);
                    case "Bard","Warlock" -> List.of(LIGHT);
                    case "Cleric" -> List.of(LIGHT,MEDIUM,SHIELDS);
                    case "Druid" -> List.of(LIGHT,SHIELDS);
                    case "Fighter","Paladin","Ranger" -> List.of(MARTIAL,LIGHT,MEDIUM,SHIELDS);
                    case "Rogue" -> List.of(LIGHT,THIEVES);
                    default -> List.of();
                };
                String startKey = c.name()+":start", multiKey = c.name()+":multi";
                List<Choice> startChoices = switch(c.name()) {
                    case "Bard" -> List.of(tools(startKey,3,MUSIC));
                    case "Monk" -> List.of(tools(startKey,1,ARTISAN,MUSIC));
                    default -> List.of();
                };
                List<Choice> multiChoices = switch(c.name()) {
                    case "Bard" -> List.of(choice(multiKey+":skill",PROFICIENT,1,Options.ALL_SKILLS,Set.of()),tools(multiKey,1,MUSIC));
                    case "Ranger","Rogue" -> List.of(choice(multiKey+":skill",PROFICIENT,1,Options.EXPLICIT,c.skillOptions()));
                    default -> List.of();
                };
                data.add(profile(owner,Phase.CLASS_START,startKey,fixed(start),startChoices));
                data.add(profile(owner,Phase.MULTICLASS,multiKey,fixed(multi),multiChoices));
            }
        }
        data.addAll(backgrounds(existing));
        feature(data,"class:Rogue:Expertise",Map.of(),List.of(choice("Rogue:expertise",EXPERTISE,2,Options.ALL_SKILLS,Set.of())));
        feature(data,"class:Bard:Expertise",Map.of(),List.of(choice("Bard:expertise",EXPERTISE,2,Options.ALL_SKILLS,Set.of())));
        feature(data,"class:Ranger:Expertise",Map.of(),List.of(choice("Ranger:expertise",EXPERTISE,2,Options.ALL_SKILLS,Set.of())));
        feature(data,"class:Ranger:Deft Explorer",Map.of(),List.of(choice("Ranger:deft",EXPERTISE,1,Options.ALL_SKILLS,Set.of()),
                choice("Ranger:deft:lang",PROFICIENT,2,Options.ALL_LANGUAGES,Set.of())));
        feature(data,"class:Wizard:Scholar",Map.of(),List.of(choice("Wizard:scholar",EXPERTISE,1,Options.EXPLICIT,
                skills("Arcana","History","Investigation","Medicine","Nature","Religion"))));
        feature(data,"class:Rogue:Slippery Mind",Map.of(savingThrowRef(Ability.WISDOM),PROFICIENT,
                savingThrowRef(Ability.CHARISMA),PROFICIENT),List.of());
        feature(data,"class:Druid:Druidic",Map.of(id("language","Druidic"),PROFICIENT),List.of());
        feature(data,"class:Rogue:Thieves' Cant",Map.of(id("language","Thieves' Cant"),PROFICIENT),
                List.of(choice("Rogue:language",PROFICIENT,1,Options.ALL_LANGUAGES,Set.of())));
        feature(data,"species:Elf:Keen Senses",Map.of(),List.of(choice("Elf:senses",PROFICIENT,1,Options.EXPLICIT,
                skills("Insight","Perception","Survival"))));
        feature(data,"species:Human:Skillful",Map.of(),List.of(choice("Human:skillful",PROFICIENT,1,Options.ALL_SKILLS,Set.of())));
        return List.copyOf(data);
    }

    static List<CharacterDefinition> backgrounds(List<CharacterDefinition> existing) {
        List<CharacterDefinition> result = new ArrayList<>();
        for (var def : existing) if (def instanceof BackgroundDefinition b) {
            String tool = switch(b.name()) {
                case "Acolyte","Sage","Scribe" -> "Calligrapher's Supplies";
                case "Criminal","Wayfarer" -> THIEVES;
                case "Charlatan" -> "Forgery Kit";
                case "Farmer" -> "Carpenter's Tools";
                case "Guide" -> "Cartographer's Tools";
                case "Hermit" -> "Herbalism Kit";
                case "Merchant","Sailor" -> "Navigator's Tools";
                default -> "";
            };
            String group = switch(b.name()) {
                case "Soldier","Guard","Noble" -> GAMES;
                case "Artisan" -> ARTISAN;
                case "Entertainer" -> MUSIC;
                default -> "";
            };
            if (tool.isEmpty() && group.isEmpty()) throw new IllegalArgumentException("Missing official background tool");
            result.add(profile(b.ref(),Phase.BACKGROUND,b.name()+":background",
                    tool.isEmpty()?Map.of():fixed(List.of(tool)),group.isEmpty()?List.of():List.of(tools(b.name()+":background",1,group))));
        }
        return result;
    }
    private static void members(List<CharacterDefinition> data,Kind kind,Set<DefinitionRef> groups,String... names) {
        for (String name : names) data.add(new TrainingDefinition(t(name),name,kind,groups));
    }
    private static Set<DefinitionRef> skills(String... names) {
        Set<DefinitionRef> result = new HashSet<>();
        for (String name : names) result.add(id("skill",name));
        return result;
    }
    private static Map<DefinitionRef,ProficiencyRank> fixed(List<String> names) {
        Map<DefinitionRef,ProficiencyRank> result = new HashMap<>();
        for (String name : names) result.put(t(name),PROFICIENT);
        return result;
    }
    private static Choice tools(String key,int count,String... groups) {
        Set<DefinitionRef> options = new HashSet<>(); for (String group : groups) options.add(t(group));
        return choice(key+":tools",PROFICIENT,count,Options.TOOL_GROUPS,options);
    }
    private static Choice choice(String key,ProficiencyRank rank,int count,Options kind,Set<DefinitionRef> options) {
        return new Choice(id("training-choice",key),rank,count,kind,options);
    }
    private static TrainingProfile profile(DefinitionRef owner,Phase phase,String key,Map<DefinitionRef,ProficiencyRank> fixed,List<Choice> choices) {
        return new TrainingProfile(id("training-profile",key),key,owner,phase,fixed,choices);
    }
    private static void feature(List<CharacterDefinition> data,String key,Map<DefinitionRef,ProficiencyRank> fixed,List<Choice> choices) {
        data.add(profile(id("feature",key),Phase.FEATURE,key,fixed,choices));
    }
}
