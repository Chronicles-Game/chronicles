package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static dev.chronicles.engine.domain.characters.Ability.*;

/** SRD 5.2.1 selection metadata. Stable IDs are derived from immutable English keys,
 * not from translated display labels. This is not a catalog of executable effects. */
final class SrdCharacterCatalog {
    private static final List<CharacterDefinition> DEFINITIONS = build();

    private SrdCharacterCatalog() {}

    static List<CharacterDefinition> definitions() { return DEFINITIONS; }

    static DefinitionRef ref(String category,String stableKey) {
        String key = "chronicles:srd-5.2.1:" + category + ":" + stableKey;
        return new DefinitionRef(UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)),1);
    }

    private static List<CharacterDefinition> build() {
        Builder b = new Builder();
        b.skills(STRENGTH,"Athletics");
        b.skills(DEXTERITY,"Acrobatics","Sleight of Hand","Stealth");
        b.skills(INTELLIGENCE,"Arcana","History","Investigation","Nature","Religion");
        b.skills(WISDOM,"Animal Handling","Insight","Medicine","Perception","Survival");
        b.skills(CHARISMA,"Deception","Intimidation","Performance","Persuasion");
        b.languages(true,"Common","Common Sign Language","Draconic","Dwarvish","Elvish","Giant",
                "Gnomish","Goblin","Halfling","Orc");
        b.languages(false,"Abyssal","Celestial","Deep Speech","Druidic","Infernal","Primordial","Sylvan",
                "Thieves' Cant","Undercommon");

        b.characterClass("Barbarian",12,and(STRENGTH),Set.of(STRENGTH,CONSTITUTION),2,
                b.skillRefs("Animal Handling","Athletics","Intimidation","Nature","Perception","Survival"),
                "Path of the Berserker","Rage","Unarmored Defense","Weapon Mastery");
        b.characterClass("Bard",8,and(CHARISMA),Set.of(DEXTERITY,CHARISMA),3,b.allSkills(),
                "College of Lore","Bardic Inspiration","Spellcasting");
        b.characterClass("Cleric",8,and(WISDOM),Set.of(WISDOM,CHARISMA),2,
                b.skillRefs("History","Insight","Medicine","Persuasion","Religion"),
                "Life Domain","Spellcasting","Divine Order");
        b.characterClass("Druid",8,and(WISDOM),Set.of(INTELLIGENCE,WISDOM),2,
                b.skillRefs("Animal Handling","Arcana","Insight","Medicine","Nature","Perception","Religion","Survival"),
                "Circle of the Land","Spellcasting","Druidic","Primal Order");
        b.characterClass("Fighter",10,List.of(Map.of(STRENGTH,13),Map.of(DEXTERITY,13)),Set.of(STRENGTH,CONSTITUTION),2,
                b.skillRefs("Acrobatics","Animal Handling","Athletics","History","Insight","Intimidation","Persuasion","Perception","Survival"),
                "Champion","Fighting Style","Second Wind","Weapon Mastery");
        b.characterClass("Monk",8,and(DEXTERITY,WISDOM),Set.of(STRENGTH,DEXTERITY),2,
                b.skillRefs("Acrobatics","Athletics","History","Insight","Religion","Stealth"),
                "Warrior of the Open Hand","Martial Arts","Unarmored Defense");
        b.characterClass("Paladin",10,and(STRENGTH,CHARISMA),Set.of(WISDOM,CHARISMA),2,
                b.skillRefs("Athletics","Insight","Intimidation","Medicine","Persuasion","Religion"),
                "Oath of Devotion","Lay On Hands","Spellcasting","Weapon Mastery");
        b.characterClass("Ranger",10,and(DEXTERITY,WISDOM),Set.of(STRENGTH,DEXTERITY),3,
                b.skillRefs("Animal Handling","Athletics","Insight","Investigation","Nature","Perception","Stealth","Survival"),
                "Hunter","Spellcasting","Favored Enemy","Weapon Mastery");
        b.characterClass("Rogue",8,and(DEXTERITY),Set.of(DEXTERITY,INTELLIGENCE),4,
                b.skillRefs("Acrobatics","Athletics","Deception","Insight","Intimidation","Investigation",
                        "Perception","Persuasion","Sleight of Hand","Stealth"),
                "Thief","Expertise","Sneak Attack","Thieves' Cant","Weapon Mastery");
        b.characterClass("Sorcerer",6,and(CHARISMA),Set.of(CONSTITUTION,CHARISMA),2,
                b.skillRefs("Arcana","Deception","Insight","Intimidation","Persuasion","Religion"),
                "Draconic Sorcery","Spellcasting","Innate Sorcery");
        b.characterClass("Warlock",8,and(CHARISMA),Set.of(WISDOM,CHARISMA),2,
                b.skillRefs("Arcana","Deception","History","Intimidation","Investigation","Nature","Religion"),
                "Fiend Patron","Eldritch Invocations","Pact Magic");
        b.characterClass("Wizard",6,and(INTELLIGENCE),Set.of(INTELLIGENCE,WISDOM),2,
                b.skillRefs("Arcana","History","Insight","Investigation","Medicine","Nature","Religion"),
                "Evoker","Spellcasting","Ritual Adept","Arcane Recovery");

        Set<Size> medium = Set.of(Size.MEDIUM);
        Set<Size> small = Set.of(Size.SMALL);
        Set<Size> either = Set.of(Size.SMALL,Size.MEDIUM);
        b.species("Dragonborn",medium,30,"Draconic Ancestry","Breath Weapon","Damage Resistance","Darkvision","Draconic Flight");
        b.species("Dwarf",medium,30,"Darkvision","Dwarven Resilience","Dwarven Toughness","Stonecunning");
        b.species("Elf",medium,30,"Darkvision","Elven Lineage","Fey Ancestry","Keen Senses","Trance");
        b.species("Gnome",small,30,"Darkvision","Gnomish Cunning","Gnomish Lineage");
        b.species("Goliath",medium,35,"Giant Ancestry","Large Form","Powerful Build");
        b.species("Halfling",small,30,"Brave","Halfling Nimbleness","Luck","Naturally Stealthy");
        b.species("Human",either,30,"Resourceful","Skillful","Versatile");
        b.species("Orc",medium,30,"Adrenaline Rush","Darkvision","Relentless Endurance");
        b.species("Tiefling",either,30,"Darkvision","Fiendish Legacy","Otherworldly Presence");

        Set<Ability> mentalAbilities = Set.of(INTELLIGENCE,WISDOM,CHARISMA);
        b.lineages("Dragonborn",Set.of(),"Black","Blue","Brass","Bronze","Copper","Gold","Green","Red","Silver","White");
        b.lineages("Elf",mentalAbilities,"Drow","High Elf");
        b.definitions.add(new LineageDefinition(ref("lineage","Elf:Wood Elf"),"Wood Elf",
                ref("species","Elf"),OptionalInt.of(35),Set.of(),mentalAbilities));
        b.lineages("Gnome",mentalAbilities,"Forest Gnome","Rock Gnome");
        b.lineages("Goliath",Set.of(),"Cloud Giant","Fire Giant","Frost Giant","Hill Giant","Stone Giant","Storm Giant");
        b.lineages("Tiefling",mentalAbilities,"Abyssal","Chthonic","Infernal");

        b.background("Acolyte",Set.of(INTELLIGENCE,WISDOM,CHARISMA),"Magic Initiate (Cleric)","Insight","Religion");
        b.background("Criminal",Set.of(DEXTERITY,CONSTITUTION,INTELLIGENCE),"Alert","Sleight of Hand","Stealth");
        b.background("Sage",Set.of(CONSTITUTION,INTELLIGENCE,WISDOM),"Magic Initiate (Wizard)","Arcana","History");
        b.background("Soldier",Set.of(STRENGTH,DEXTERITY,CONSTITUTION),"Savage Attacker","Athletics","Intimidation");
        b.definitions.addAll(OfficialFeatCatalog.srd());
        b.definitions.addAll(OfficialTrainingCatalog.srd(b.definitions));
        b.definitions.add(OfficialFeatCatalog.skilledTraining());
        return List.copyOf(b.definitions);
    }

    private static List<Map<Ability,Integer>> and(Ability... abilities) {
        Map<Ability,Integer> requirements = new EnumMap<>(Ability.class);
        for (Ability ability : abilities) requirements.put(ability,13);
        return List.of(requirements);
    }

    private static final class Builder {
        private final List<CharacterDefinition> definitions = new ArrayList<>();

        void skills(Ability ability,String... names) {
            for (String name : names) definitions.add(new SkillDefinition(ref("skill",name),name,ability));
        }

        Set<DefinitionRef> skillRefs(String... names) {
            Set<DefinitionRef> refs = new LinkedHashSet<>();
            for (String name : names) refs.add(ref("skill",name));
            return refs;
        }

        Set<DefinitionRef> allSkills() {
            Set<DefinitionRef> refs = new LinkedHashSet<>();
            for (CharacterDefinition definition : definitions) {
                if (definition instanceof SkillDefinition skill) refs.add(skill.ref());
            }
            return refs;
        }

        void languages(boolean standard,String... names) {
            for (String name : names) definitions.add(new LanguageDefinition(ref("language",name),name,standard));
        }

        Set<DefinitionRef> features(String owner,FeatureKind kind,String... names) {
            Set<DefinitionRef> refs = new LinkedHashSet<>();
            for (String name : names) {
                DefinitionRef feature = ref("feature",owner + ":" + name);
                if (feature.equals(ref("feature","species:Human:Versatile"))) {
                    definitions.add(new FeatureDefinition(feature,name,kind,FeatureSelection.ORIGIN_FEAT_CHOICE,
                            Optional.of(FeatureGrantRule.featChoice(Set.of(FeatureKind.ORIGIN_FEAT)))));
                } else definitions.add(new FeatureDefinition(feature,name,kind));
                refs.add(feature);
            }
            return refs;
        }

        void characterClass(String name,int sides,List<Map<Ability,Integer>> multiclass,Set<Ability> saves,
                            int skillCount,Set<DefinitionRef> skills,String subclass,String... firstLevelFeatures) {
            DefinitionRef id = ref("class",name);
            Map<Integer,List<String>> schedule = new HashMap<>(OfficialFeatureSchedules.coreAfterFirstLevel(name));
            schedule.put(1,List.of(firstLevelFeatures));
            definitions.add(new ClassDefinition(id,name,sides,20,3,multiclass,saves,skillCount,skills,
                    OfficialFeatureSchedules.resolve(schedule,FeatureKind.CLASS_FEATURE,
                            key -> ref("feature","class:" + name + ":" + key),definitions),
                    Optional.of(OfficialNumericProgression.forClass(name))));
            definitions.add(new SubclassDefinition(ref("subclass",name + ":" + subclass),subclass,id,
                    OfficialFeatureSchedules.resolve(OfficialFeatureSchedules.srdSubclass(subclass),FeatureKind.SUBCLASS_FEATURE,
                            key -> ref("feature","subclass:" + name + ":" + subclass + ":" + key),definitions)));
        }

        void species(String name,Set<Size> sizes,int speed,String... traits) {
            definitions.add(new SpeciesDefinition(ref("species",name),name,sizes,speed,
                    features("species:" + name,FeatureKind.SPECIES_TRAIT,traits)));
        }

        void lineages(String parent,Set<Ability> spellcastingAbilities,String... names) {
            for (String name : names) definitions.add(new LineageDefinition(
                    ref("lineage",parent + ":" + name),name,ref("species",parent),OptionalInt.empty(),Set.of(),spellcastingAbilities));
        }

        void background(String name,Set<Ability> abilities,String feat,String... skills) {
            definitions.add(new BackgroundDefinition(ref("background",name),name,abilities,
                    List.of(List.of(1,2),List.of(1,1,1)),20,skillRefs(skills),
                    Set.of(OfficialFeatCatalog.srdOriginRef(feat))));
        }
    }
}
