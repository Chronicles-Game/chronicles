package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static dev.chronicles.engine.domain.characters.Ability.*;

/**
 * Additional PHB 2024 selection metadata for the explicitly selected official profile.
 * The shared SRD definitions retain their original identities. Names and independently
 * represented rule facts only; no copied descriptions, artwork or executable effects.
 */
final class Phb2024CharacterCatalog {
    private static final List<CharacterDefinition> DEFINITIONS = build();

    private Phb2024CharacterCatalog() {}

    static List<CharacterDefinition> definitions() { return DEFINITIONS; }

    private static DefinitionRef ref(String category,String stableKey) {
        String key = "chronicles:phb-2024:" + category + ":" + stableKey;
        return new DefinitionRef(UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)),1);
    }

    private static List<CharacterDefinition> build() {
        Builder b = new Builder();
        b.subclasses("Barbarian","Path of the Wild Heart","Path of the World Tree","Path of the Zealot");
        b.subclasses("Bard","College of Dance","College of Glamour","College of Valor");
        b.subclasses("Cleric","Light Domain","Trickery Domain","War Domain");
        b.subclasses("Druid","Circle of the Moon","Circle of the Sea","Circle of the Stars");
        b.subclasses("Fighter","Battle Master","Eldritch Knight","Psi Warrior");
        b.subclasses("Monk","Warrior of Mercy","Warrior of Shadow","Warrior of the Elements");
        b.subclasses("Paladin","Oath of the Ancients","Oath of Glory","Oath of Vengeance");
        b.subclasses("Ranger","Beast Master","Fey Wanderer","Gloom Stalker");
        b.subclasses("Rogue","Arcane Trickster","Assassin","Soulknife");
        b.subclasses("Sorcerer","Aberrant Sorcery","Clockwork Sorcery","Wild Magic Sorcery");
        b.subclasses("Warlock","Archfey Patron","Celestial Patron","Great Old One Patron");
        b.subclasses("Wizard","Abjurer","Diviner","Illusionist");

        b.species("Aasimar",Set.of(Size.SMALL,Size.MEDIUM),30,
                "Celestial Resistance","Darkvision","Healing Hands","Light Bearer","Celestial Revelation");

        b.background("Artisan",Set.of(STRENGTH,DEXTERITY,INTELLIGENCE),"Crafter","Investigation","Persuasion");
        b.background("Charlatan",Set.of(DEXTERITY,CONSTITUTION,CHARISMA),"Skilled","Deception","Sleight of Hand");
        b.background("Entertainer",Set.of(STRENGTH,DEXTERITY,CHARISMA),"Musician","Acrobatics","Performance");
        b.background("Farmer",Set.of(STRENGTH,CONSTITUTION,WISDOM),"Tough","Animal Handling","Nature");
        b.background("Guard",Set.of(STRENGTH,INTELLIGENCE,WISDOM),"Alert","Athletics","Perception");
        b.background("Guide",Set.of(DEXTERITY,CONSTITUTION,WISDOM),"Magic Initiate (Druid)","Stealth","Survival");
        b.background("Hermit",Set.of(CONSTITUTION,WISDOM,CHARISMA),"Healer","Medicine","Religion");
        b.background("Merchant",Set.of(CONSTITUTION,INTELLIGENCE,CHARISMA),"Lucky","Animal Handling","Persuasion");
        b.background("Noble",Set.of(STRENGTH,INTELLIGENCE,CHARISMA),"Skilled","History","Persuasion");
        b.background("Sailor",Set.of(STRENGTH,DEXTERITY,WISDOM),"Tavern Brawler","Acrobatics","Perception");
        b.background("Scribe",Set.of(DEXTERITY,INTELLIGENCE,WISDOM),"Skilled","Investigation","Perception");
        b.background("Wayfarer",Set.of(DEXTERITY,WISDOM,CHARISMA),"Lucky","Insight","Stealth");
        b.definitions.addAll(OfficialTrainingCatalog.backgrounds(b.definitions));
        return List.copyOf(b.definitions);
    }

    private static final class Builder {
        private final List<CharacterDefinition> definitions = new ArrayList<>();
        private final Map<String,DefinitionRef> originFeats = new HashMap<>();

        Builder() {
            // Reuse existing identities wherever the SRD already defines the same grant.
            for (CharacterDefinition definition : SrdCharacterCatalog.definitions()) {
                if (definition instanceof FeatureDefinition feature && feature.kind() == FeatureKind.ORIGIN_FEAT) {
                    originFeats.put(feature.name(),feature.ref());
                }
            }
        }

        void subclasses(String parent,String... names) {
            DefinitionRef classRef = SrdCharacterCatalog.ref("class",parent);
            for (String name : names) {
                definitions.add(new SubclassDefinition(ref("subclass",parent + ":" + name),name,classRef,
                        OfficialFeatureSchedules.resolve(OfficialFeatureSchedules.phbSubclass(name),FeatureKind.SUBCLASS_FEATURE,
                                key -> ref("feature","subclass:" + parent + ":" + name + ":" + key),definitions),
                        OfficialNumericProgression.forSubclass(name)));
            }
        }

        void species(String name,Set<Size> sizes,int speed,String... traits) {
            Set<DefinitionRef> refs = new HashSet<>();
            for (String trait : traits) {
                DefinitionRef id = ref("feature","species:" + name + ":" + trait);
                definitions.add(new FeatureDefinition(id,trait,FeatureKind.SPECIES_TRAIT));
                refs.add(id);
            }
            definitions.add(new SpeciesDefinition(ref("species",name),name,sizes,speed,refs));
        }

        void background(String name,Set<Ability> abilities,String feat,String firstSkill,String secondSkill) {
            DefinitionRef featRef = originFeats.computeIfAbsent(feat, key -> {
                DefinitionRef id = ref("feature","origin-feat:" + key);
                definitions.add(FeatureDefinition.feat(id,key,FeatureKind.ORIGIN_FEAT,FeatRule.once()));
                return id;
            });
            definitions.add(new BackgroundDefinition(ref("background",name),name,abilities,
                    List.of(List.of(1,2),List.of(1,1,1)),20,
                    Set.of(SrdCharacterCatalog.ref("skill",firstSkill),SrdCharacterCatalog.ref("skill",secondSkill)),
                    Set.of(featRef)));
        }
    }
}
