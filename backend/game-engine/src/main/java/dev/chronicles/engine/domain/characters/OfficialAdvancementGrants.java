package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.characters.CharacterDefinition.FeatureSelection;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;
import java.util.stream.Collectors;

/** Reviewed, choice-free acquisitions from the SRD 2024-based class tables.
 * This allowlist is intentionally incomplete: unknown features must not be assumed automatic.
 * IDs are from stable catalog keys, not names supplied by custom content.
 */
final class OfficialAdvancementGrants {
    private OfficialAdvancementGrants() {}
    private static final Set<DefinitionRef> UNLOCKS = List.of(
            "class:Fighter:Action Surge","class:Fighter:Tactical Mind","class:Fighter:Extra Attack",
            "class:Fighter:Tactical Shift","class:Fighter:Indomitable","class:Fighter:Tactical Master",
            "class:Fighter:Two Extra Attacks","class:Fighter:Studied Attacks","class:Fighter:Three Extra Attacks",
            "subclass:Fighter:Champion:Improved Critical","subclass:Fighter:Champion:Remarkable Athlete",
            "subclass:Fighter:Champion:Heroic Warrior","subclass:Fighter:Champion:Superior Critical",
            "class:Monk:Deflect Attacks","class:Monk:Slow Fall","class:Monk:Extra Attack",
            "class:Monk:Stunning Strike","subclass:Monk:Warrior of the Open Hand:Open Hand Technique",
            "class:Barbarian:Danger Sense","class:Barbarian:Reckless Attack","class:Barbarian:Extra Attack",
            "class:Barbarian:Fast Movement","class:Rogue:Cunning Action","class:Rogue:Steady Aim",
            "class:Rogue:Uncanny Dodge","class:Rogue:Evasion","class:Rogue:Reliable Talent",
            "class:Rogue:Expertise","class:Rogue:Thieves' Cant","class:Rogue:Sneak Attack","class:Rogue:Slippery Mind",
            "class:Bard:Expertise","class:Ranger:Expertise","class:Ranger:Deft Explorer",
            "class:Wizard:Scholar","class:Druid:Druidic","class:Monk:Martial Arts","class:Monk:Unarmored Defense"
    ).stream().map(key -> SrdCharacterCatalog.ref("feature",key)).collect(Collectors.toUnmodifiableSet());

    static Optional<FeatureGrantRule> forMilestone(DefinitionRef ref,FeatureSelection selection) {
        if (selection==FeatureSelection.ELIGIBLE_FEAT) {
            // Currently only the Ability Score Improvement feat is supported here.
            // Other eligible feats remain the responsibility of the Feat System.
            return Optional.of(FeatureGrantRule.abilityIncrease(
                    new FeatureGrantRule.AbilityIncrease(4,20,List.of(List.of(2),List.of(1,1)))));
        }
        return UNLOCKS.contains(ref) ? Optional.of(FeatureGrantRule.unlock()) : Optional.empty();
    }
}
