package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import java.util.*;
import java.util.function.Function;

/** Level-indexed identity metadata. Does not execute or quantify feature effects.
 * Core class and SRD subclass milestones follow SRD 5.2.1.
 * Additional subclass milestones follow the 2024 reference profile.
 */
final class OfficialFeatureSchedules {
    private OfficialFeatureSchedules() {}

    private static Map.Entry<Integer,List<String>> at(int level,String... names) {
        return Map.entry(level,List.of(names));
    }

    /** One identity per feature within its owning class/subclass; repeated
     * milestones refer to the same feature, not duplicate catalog entries.
     * A repeated level is an upgrade/selection opportunity, not automatic stacking. */
    static Map<Integer,Set<DefinitionRef>> resolve(Map<Integer,List<String>> schedule,
            FeatureKind kind, Function<String,DefinitionRef> idFor, List<CharacterDefinition> sink) {
        Map<String,DefinitionRef> featureIds = new HashMap<>();
        Map<Integer,Set<DefinitionRef>> result = new TreeMap<>();
        for (var entry : new TreeMap<>(schedule).entrySet()) {
            Set<DefinitionRef> refs = new HashSet<>();
            for (String name : entry.getValue()) {
                refs.add(featureIds.computeIfAbsent(name, key -> {
                    DefinitionRef id = idFor.apply(key);
                    FeatureSelection selection = FeatureSelection.UNSPECIFIED;
                    if (kind == FeatureKind.CLASS_FEATURE) {
                        if (key.equals("Ability Score Improvement")) selection = FeatureSelection.ELIGIBLE_FEAT;
                        if (key.equals("Epic Boon")) selection = FeatureSelection.EPIC_BOON_OR_ELIGIBLE_FEAT;
                    }
                    if (key.equals("Fighting Style") || key.equals("Additional Fighting Style"))
                        selection = FeatureSelection.FIGHTING_STYLE_FEAT_CHOICE;
                    // Tags are assigned once from reviewed official schedule data,
                    // not interpreted from runtime or player-supplied display names.
                    Set<FeatureCapability> capabilities = switch (key) {
                        case "Fighting Style", "Additional Fighting Style" -> Set.of(FeatureCapability.FIGHTING_STYLE);
                        case "Spellcasting" -> Set.of(FeatureCapability.SPELLCASTING);
                        default -> Set.of();
                    };
                    sink.add(new FeatureDefinition(id,key,kind,selection,OfficialAdvancementGrants.forMilestone(id,selection),
                            Optional.empty(),capabilities));
                    return id;
                }));
            }
            result.put(entry.getKey(),Set.copyOf(refs));
        }
        return Map.copyOf(result);
    }

    static Map<Integer,List<String>> coreAfterFirstLevel(String name) {
        return switch (name) {
            case "Barbarian" -> Map.ofEntries(
                    at(2,"Danger Sense","Reckless Attack"),
                    at(3,"Primal Knowledge"),
                    at(4,"Ability Score Improvement"),
                    at(5,"Extra Attack","Fast Movement"),
                    at(7,"Feral Instinct","Instinctive Pounce"),
                    at(8,"Ability Score Improvement"),
                    at(9,"Brutal Strike"),
                    at(11,"Relentless Rage"),
                    at(12,"Ability Score Improvement"),
                    at(13,"Improved Brutal Strike"),
                    at(15,"Persistent Rage"),
                    at(16,"Ability Score Improvement"),
                    at(17,"Improved Brutal Strike"),
                    at(18,"Indomitable Might"),
                    at(19,"Epic Boon"),
                    at(20,"Primal Champion"));
            case "Bard" -> Map.ofEntries(
                    at(2,"Expertise","Jack of All Trades"),
                    at(4,"Ability Score Improvement"),
                    at(5,"Font of Inspiration"),
                    at(7,"Countercharm"),
                    at(8,"Ability Score Improvement"),
                    at(9,"Expertise"),
                    at(10,"Magical Secrets"),
                    at(12,"Ability Score Improvement"),
                    at(16,"Ability Score Improvement"),
                    at(18,"Superior Inspiration"),
                    at(19,"Epic Boon"),
                    at(20,"Words of Creation"));
            case "Cleric" -> Map.ofEntries(
                    at(2,"Channel Divinity"),
                    at(4,"Ability Score Improvement"),
                    at(5,"Sear Undead"),
                    at(7,"Blessed Strikes"),
                    at(8,"Ability Score Improvement"),
                    at(10,"Divine Intervention"),
                    at(12,"Ability Score Improvement"),
                    at(14,"Improved Blessed Strikes"),
                    at(16,"Ability Score Improvement"),
                    at(19,"Epic Boon"),
                    at(20,"Greater Divine Intervention"));
            case "Druid" -> Map.ofEntries(
                    at(2,"Wild Shape","Wild Companion"),
                    at(4,"Ability Score Improvement"),
                    at(5,"Wild Resurgence"),
                    at(7,"Elemental Fury"),
                    at(8,"Ability Score Improvement"),
                    at(12,"Ability Score Improvement"),
                    at(15,"Improved Elemental Fury"),
                    at(16,"Ability Score Improvement"),
                    at(18,"Beast Spells"),
                    at(19,"Epic Boon"),
                    at(20,"Archdruid"));
            case "Fighter" -> Map.ofEntries(
                    at(2,"Action Surge","Tactical Mind"),
                    at(4,"Ability Score Improvement"),
                    at(5,"Extra Attack","Tactical Shift"),
                    at(6,"Ability Score Improvement"),
                    at(8,"Ability Score Improvement"),
                    at(9,"Indomitable","Tactical Master"),
                    at(11,"Two Extra Attacks"),
                    at(12,"Ability Score Improvement"),
                    at(13,"Indomitable","Studied Attacks"),
                    at(14,"Ability Score Improvement"),
                    at(16,"Ability Score Improvement"),
                    at(17,"Action Surge","Indomitable"),
                    at(19,"Epic Boon"),
                    at(20,"Three Extra Attacks"));
            case "Monk" -> Map.ofEntries(
                    at(2,"Monk's Focus","Unarmored Movement","Uncanny Metabolism"),
                    at(3,"Deflect Attacks"),
                    at(4,"Ability Score Improvement","Slow Fall"),
                    at(5,"Extra Attack","Stunning Strike"),
                    at(6,"Empowered Strikes"),
                    at(7,"Evasion"),
                    at(8,"Ability Score Improvement"),
                    at(9,"Acrobatic Movement"),
                    at(10,"Heightened Focus","Self-Restoration"),
                    at(12,"Ability Score Improvement"),
                    at(13,"Deflect Energy"),
                    at(14,"Disciplined Survivor"),
                    at(15,"Perfect Focus"),
                    at(16,"Ability Score Improvement"),
                    at(18,"Superior Defense"),
                    at(19,"Epic Boon"),
                    at(20,"Body and Mind"));
            case "Paladin" -> Map.ofEntries(
                    at(2,"Fighting Style","Paladin's Smite"),
                    at(3,"Channel Divinity"),
                    at(4,"Ability Score Improvement"),
                    at(5,"Extra Attack","Faithful Steed"),
                    at(6,"Aura of Protection"),
                    at(8,"Ability Score Improvement"),
                    at(9,"Abjure Foes"),
                    at(10,"Aura of Courage"),
                    at(11,"Radiant Strikes"),
                    at(12,"Ability Score Improvement"),
                    at(14,"Restoring Touch"),
                    at(16,"Ability Score Improvement"),
                    at(18,"Aura Expansion"),
                    at(19,"Epic Boon"));
            case "Ranger" -> Map.ofEntries(
                    at(2,"Deft Explorer","Fighting Style"),
                    at(4,"Ability Score Improvement"),
                    at(5,"Extra Attack"),
                    at(6,"Roving"),
                    at(8,"Ability Score Improvement"),
                    at(9,"Expertise"),
                    at(10,"Tireless"),
                    at(12,"Ability Score Improvement"),
                    at(13,"Relentless Hunter"),
                    at(14,"Nature's Veil"),
                    at(16,"Ability Score Improvement"),
                    at(17,"Precise Hunter"),
                    at(18,"Feral Senses"),
                    at(19,"Epic Boon"),
                    at(20,"Foe Slayer"));
            case "Rogue" -> Map.ofEntries(
                    at(2,"Cunning Action"),
                    at(3,"Steady Aim"),
                    at(4,"Ability Score Improvement"),
                    at(5,"Cunning Strike","Uncanny Dodge"),
                    at(6,"Expertise"),
                    at(7,"Evasion","Reliable Talent"),
                    at(8,"Ability Score Improvement"),
                    at(10,"Ability Score Improvement"),
                    at(11,"Improved Cunning Strike"),
                    at(12,"Ability Score Improvement"),
                    at(14,"Devious Strikes"),
                    at(15,"Slippery Mind"),
                    at(16,"Ability Score Improvement"),
                    at(18,"Elusive"),
                    at(19,"Epic Boon"),
                    at(20,"Stroke of Luck"));
            case "Sorcerer" -> Map.ofEntries(
                    at(2,"Font of Magic","Metamagic"),
                    at(4,"Ability Score Improvement"),
                    at(5,"Sorcerous Restoration"),
                    at(7,"Sorcery Incarnate"),
                    at(8,"Ability Score Improvement"),
                    at(10,"Metamagic"),
                    at(12,"Ability Score Improvement"),
                    at(16,"Ability Score Improvement"),
                    at(17,"Metamagic"),
                    at(19,"Epic Boon"),
                    at(20,"Arcane Apotheosis"));
            case "Warlock" -> Map.ofEntries(
                    at(2,"Magical Cunning"),
                    at(4,"Ability Score Improvement"),
                    at(8,"Ability Score Improvement"),
                    at(9,"Contact Patron"),
                    at(11,"Mystic Arcanum"),
                    at(12,"Ability Score Improvement"),
                    at(13,"Mystic Arcanum"),
                    at(15,"Mystic Arcanum"),
                    at(16,"Ability Score Improvement"),
                    at(17,"Mystic Arcanum"),
                    at(19,"Epic Boon"),
                    at(20,"Eldritch Master"));
            case "Wizard" -> Map.ofEntries(
                    at(2,"Scholar"),
                    at(4,"Ability Score Improvement"),
                    at(5,"Memorize Spell"),
                    at(8,"Ability Score Improvement"),
                    at(12,"Ability Score Improvement"),
                    at(16,"Ability Score Improvement"),
                    at(18,"Spell Mastery"),
                    at(19,"Epic Boon"),
                    at(20,"Signature Spells"));
            default -> throw new IllegalArgumentException("Missing official schedule: "+name);
        };
    }

    static Map<Integer,List<String>> srdSubclass(String name) {
        return switch (name) {
            case "Path of the Berserker" -> Map.ofEntries(
                    at(3,"Frenzy"),
                    at(6,"Mindless Rage"),
                    at(10,"Retaliation"),
                    at(14,"Intimidating Presence"));
            case "College of Lore" -> Map.ofEntries(
                    at(3,"Bonus Proficiencies","Cutting Words"),
                    at(6,"Magical Discoveries"),
                    at(14,"Peerless Skill"));
            case "Life Domain" -> Map.ofEntries(
                    at(3,"Disciple of Life","Life Domain Spells","Preserve Life"),
                    at(6,"Blessed Healer"),
                    at(17,"Supreme Healing"));
            case "Circle of the Land" -> Map.ofEntries(
                    at(3,"Circle of the Land Spells","Land's Aid"),
                    at(6,"Natural Recovery"),
                    at(10,"Nature's Ward"),
                    at(14,"Nature's Sanctuary"));
            case "Champion" -> Map.ofEntries(
                    at(3,"Improved Critical","Remarkable Athlete"),
                    at(7,"Additional Fighting Style"),
                    at(10,"Heroic Warrior"),
                    at(15,"Superior Critical"),
                    at(18,"Survivor"));
            case "Warrior of the Open Hand" -> Map.ofEntries(
                    at(3,"Open Hand Technique"),
                    at(6,"Wholeness of Body"),
                    at(11,"Fleet Step"),
                    at(17,"Quivering Palm"));
            case "Oath of Devotion" -> Map.ofEntries(
                    at(3,"Oath of Devotion Spells","Sacred Weapon"),
                    at(7,"Aura of Devotion"),
                    at(15,"Smite of Protection"),
                    at(20,"Holy Nimbus"));
            case "Hunter" -> Map.ofEntries(
                    at(3,"Hunter's Lore","Hunter's Prey"),
                    at(7,"Defensive Tactics"),
                    at(11,"Superior Hunter's Prey"),
                    at(15,"Superior Hunter's Defense"));
            case "Thief" -> Map.ofEntries(
                    at(3,"Fast Hands","Second-Story Work"),
                    at(9,"Supreme Sneak"),
                    at(13,"Use Magic Device"),
                    at(17,"Thief's Reflexes"));
            case "Draconic Sorcery" -> Map.ofEntries(
                    at(3,"Draconic Resilience","Draconic Spells"),
                    at(6,"Elemental Affinity"),
                    at(14,"Dragon Wings"),
                    at(18,"Dragon Companion"));
            case "Fiend Patron" -> Map.ofEntries(
                    at(3,"Dark One's Blessing","Fiend Spells"),
                    at(6,"Dark One's Own Luck"),
                    at(10,"Fiendish Resilience"),
                    at(14,"Hurl Through Hell"));
            case "Evoker" -> Map.ofEntries(
                    at(3,"Evocation Savant","Potent Cantrip"),
                    at(6,"Sculpt Spells"),
                    at(10,"Empowered Evocation"),
                    at(14,"Overchannel"));
            default -> throw new IllegalArgumentException("Missing official schedule: "+name);
        };
    }

    static Map<Integer,List<String>> phbSubclass(String name) {
        return switch (name) {
            case "Path of the Wild Heart" -> Map.ofEntries(
                    at(3,"Animal Speaker","Rage of the Wilds"),
                    at(6,"Aspect of the Wilds"),
                    at(10,"Nature Speaker"),
                    at(14,"Power of the Wilds"));
            case "Path of the World Tree" -> Map.ofEntries(
                    at(3,"Vitality of the Tree"),
                    at(6,"Branches of the Tree"),
                    at(10,"Battering Roots"),
                    at(14,"Travel along the Tree"));
            case "Path of the Zealot" -> Map.ofEntries(
                    at(3,"Divine Fury","Warrior of the Gods"),
                    at(6,"Fanatical Focus"),
                    at(10,"Zealous Presence"),
                    at(14,"Rage of the Gods"));
            case "College of Dance" -> Map.ofEntries(
                    at(3,"Dazzling Footwork"),
                    at(6,"Inspiring Movement","Tandem Footwork"),
                    at(14,"Leading Evasion"));
            case "College of Glamour" -> Map.ofEntries(
                    at(3,"Beguiling Magic","Mantle of Inspiration"),
                    at(6,"Mantle of Majesty"),
                    at(14,"Unbreakable Majesty"));
            case "College of Valor" -> Map.ofEntries(
                    at(3,"Combat Inspiration","Martial Training"),
                    at(6,"Extra Attack"),
                    at(14,"Battle Magic"));
            case "Light Domain" -> Map.ofEntries(
                    at(3,"Light Domain Spells","Radiance of the Dawn","Warding Flare"),
                    at(6,"Improved Warding Flare"),
                    at(17,"Corona of Light"));
            case "Trickery Domain" -> Map.ofEntries(
                    at(3,"Blessing of the Trickster","Invoke Duplicity","Trickery Domain Spells"),
                    at(6,"Trickster's Transposition"),
                    at(17,"Improved Duplicity"));
            case "War Domain" -> Map.ofEntries(
                    at(3,"Guided Strike","War Domain Spells","War Priest"),
                    at(6,"War God's Blessing"),
                    at(17,"Avatar of Battle"));
            case "Circle of the Moon" -> Map.ofEntries(
                    at(3,"Circle Forms","Circle of the Moon Spells"),
                    at(6,"Improved Circle Forms"),
                    at(10,"Moonlight Step"),
                    at(14,"Lunar Form"));
            case "Circle of the Sea" -> Map.ofEntries(
                    at(3,"Circle of the Sea Spells","Wrath of the Sea"),
                    at(6,"Aquatic Affinity"),
                    at(10,"Stormborn"),
                    at(14,"Oceanic Gift"));
            case "Circle of the Stars" -> Map.ofEntries(
                    at(3,"Star Map","Starry Form"),
                    at(6,"Cosmic Omen"),
                    at(10,"Twinkling Constellations"),
                    at(14,"Full of Stars"));
            case "Battle Master" -> Map.ofEntries(
                    at(3,"Combat Superiority","Student of War"),
                    at(7,"Know Your Enemy"),
                    at(10,"Improved Combat Superiority"),
                    at(15,"Relentless"),
                    at(18,"Ultimate Combat Superiority"));
            case "Eldritch Knight" -> Map.ofEntries(
                    at(3,"Spellcasting","War Bond"),
                    at(7,"War Magic"),
                    at(10,"Eldritch Strike"),
                    at(15,"Arcane Charge"),
                    at(18,"Improved War Magic"));
            case "Psi Warrior" -> Map.ofEntries(
                    at(3,"Psionic Power"),
                    at(7,"Telekinetic Adept"),
                    at(10,"Guarded Mind"),
                    at(15,"Bulwark of Force"),
                    at(18,"Telekinetic Master"));
            case "Warrior of Mercy" -> Map.ofEntries(
                    at(3,"Hand of Harm","Hand of Healing","Implements of Mercy"),
                    at(6,"Physician's Touch"),
                    at(11,"Flurry of Healing and Harm"),
                    at(17,"Hand of Ultimate Mercy"));
            case "Warrior of Shadow" -> Map.ofEntries(
                    at(3,"Shadow Arts"),
                    at(6,"Shadow Step"),
                    at(11,"Improved Shadow Step"),
                    at(17,"Cloak of Shadows"));
            case "Warrior of the Elements" -> Map.ofEntries(
                    at(3,"Elemental Attunement","Manipulate Elements"),
                    at(6,"Elemental Burst"),
                    at(11,"Stride of the Elements"),
                    at(17,"Elemental Epitome"));
            case "Oath of the Ancients" -> Map.ofEntries(
                    at(3,"Nature's Wrath","Oath of the Ancients Spells"),
                    at(7,"Aura of Warding"),
                    at(15,"Undying Sentinel"),
                    at(20,"Elder Champion"));
            case "Oath of Glory" -> Map.ofEntries(
                    at(3,"Inspiring Smite","Oath of Glory Spells","Peerless Athlete"),
                    at(7,"Aura of Alacrity"),
                    at(15,"Glorious Defense"),
                    at(20,"Living Legend"));
            case "Oath of Vengeance" -> Map.ofEntries(
                    at(3,"Oath of Vengeance Spells","Vow of Enmity"),
                    at(7,"Relentless Avenger"),
                    at(15,"Soul of Vengeance"),
                    at(20,"Avenging Angel"));
            case "Beast Master" -> Map.ofEntries(
                    at(3,"Primal Companion"),
                    at(7,"Exceptional Training"),
                    at(11,"Bestial Fury"),
                    at(15,"Share Spells"));
            case "Fey Wanderer" -> Map.ofEntries(
                    at(3,"Dreadful Strikes","Fey Wanderer Spells","Otherworldly Glamour"),
                    at(7,"Beguiling Twist"),
                    at(11,"Fey Reinforcements"),
                    at(15,"Misty Wanderer"));
            case "Gloom Stalker" -> Map.ofEntries(
                    at(3,"Dread Ambusher","Gloom Stalker Spells","Umbral Sight"),
                    at(7,"Iron Mind"),
                    at(11,"Stalker's Flurry"),
                    at(15,"Shadowy Dodge"));
            case "Arcane Trickster" -> Map.ofEntries(
                    at(3,"Spellcasting","Mage Hand Legerdemain"),
                    at(9,"Magical Ambush"),
                    at(13,"Versatile Trickster"),
                    at(17,"Spell Thief"));
            case "Assassin" -> Map.ofEntries(
                    at(3,"Assassinate","Assassin's Tools"),
                    at(9,"Infiltration Expertise"),
                    at(13,"Envenom Weapons"),
                    at(17,"Death Strike"));
            case "Soulknife" -> Map.ofEntries(
                    at(3,"Psionic Power","Psychic Blades"),
                    at(9,"Soul Blades"),
                    at(13,"Psychic Veil"),
                    at(17,"Rend Mind"));
            case "Aberrant Sorcery" -> Map.ofEntries(
                    at(3,"Psionic Spells","Telepathic Speech"),
                    at(6,"Psionic Sorcery","Psychic Defenses"),
                    at(14,"Revelation in Flesh"),
                    at(18,"Warping Implosion"));
            case "Clockwork Sorcery" -> Map.ofEntries(
                    at(3,"Clockwork Spells","Restore Balance"),
                    at(6,"Bastion of Law"),
                    at(14,"Trance of Order"),
                    at(18,"Clockwork Cavalcade"));
            case "Wild Magic Sorcery" -> Map.ofEntries(
                    at(3,"Wild Magic Surge","Tides of Chaos"),
                    at(6,"Bend Luck"),
                    at(14,"Controlled Chaos"),
                    at(18,"Tamed Surge"));
            case "Archfey Patron" -> Map.ofEntries(
                    at(3,"Archfey Spells","Steps of the Fey"),
                    at(6,"Misty Escape"),
                    at(10,"Beguiling Defenses"),
                    at(14,"Bewitching Magic"));
            case "Celestial Patron" -> Map.ofEntries(
                    at(3,"Celestial Spells","Healing Light"),
                    at(6,"Radiant Soul"),
                    at(10,"Celestial Resilience"),
                    at(14,"Searing Vengeance"));
            case "Great Old One Patron" -> Map.ofEntries(
                    at(3,"Awakened Mind","Great Old One Spells","Psychic Spells"),
                    at(6,"Clairvoyant Combatant"),
                    at(10,"Eldritch Hex","Thought Shield"),
                    at(14,"Create Thrall"));
            case "Abjurer" -> Map.ofEntries(
                    at(3,"Abjuration Savant","Arcane Ward"),
                    at(6,"Projected Ward"),
                    at(10,"Spell Breaker"),
                    at(14,"Spell Resistance"));
            case "Diviner" -> Map.ofEntries(
                    at(3,"Divination Savant","Portent"),
                    at(6,"Expert Divination"),
                    at(10,"The Third Eye"),
                    at(14,"Greater Portent"));
            case "Illusionist" -> Map.ofEntries(
                    at(3,"Illusion Savant","Improved Illusions"),
                    at(6,"Phantasmal Creatures"),
                    at(10,"Illusory Self"),
                    at(14,"Illusory Reality"));
            default -> throw new IllegalArgumentException("Missing official schedule: "+name);
        };
    }
}
