package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.FeatRule.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static dev.chronicles.engine.domain.characters.Ability.*;

/** SRD 5.2.1 feat prerequisite, category and repetition facts.
 * Supported benefits are structured; other effects remain unresolved. No copied descriptive text.
 * Existing origin refs are deliberately unchanged, including the two previously
 * PHB-only selection records which also belong in the SRD catalog.
 */
final class OfficialFeatCatalog {
    private OfficialFeatCatalog() {}

    private static final UUID MAGIC_INITIATE_FAMILY = SrdCharacterCatalog.ref("feat-family","Magic Initiate").id();

    static DefinitionRef srdOriginRef(String name) {
        return switch (name) {
            case "Alert" -> SrdCharacterCatalog.ref("feature","background:Criminal:Alert");
            case "Savage Attacker" -> SrdCharacterCatalog.ref("feature","background:Soldier:Savage Attacker");
            case "Magic Initiate (Cleric)" -> SrdCharacterCatalog.ref("feature","background:Acolyte:Magic Initiate (Cleric)");
            case "Magic Initiate (Wizard)" -> SrdCharacterCatalog.ref("feature","background:Sage:Magic Initiate (Wizard)");
            // Preserve the original optional profile refs without loading PHB during SRD initialization.
            case "Skilled","Magic Initiate (Druid)" -> new DefinitionRef(UUID.nameUUIDFromBytes(
                    ("chronicles:phb-2024:feature:origin-feat:"+name).getBytes(StandardCharsets.UTF_8)),1);
            default -> throw new IllegalArgumentException("Unknown SRD origin feat: "+name);
        };
    }

    static List<FeatureDefinition> srd() {
        List<FeatureDefinition> result = new ArrayList<>();
        result.add(origin("Alert",FeatRule.once()));
        result.add(origin("Savage Attacker",FeatRule.once()));
        result.add(origin("Skilled",rule(RepeatPolicy.REPEATABLE,Requirement.none()).withBenefit(new FeatBenefit.Training(skilledTraining().ref()))));
        for (String spellList : List.of("Cleric","Druid","Wizard")) {
            result.add(origin("Magic Initiate ("+spellList+")",
                    new FeatRule(List.of(Requirement.none()),RepeatPolicy.DISTINCT_VARIANT,
                            Optional.of(new Variant(MAGIC_INITIATE_FAMILY,SrdCharacterCatalog.ref("class",spellList))))));
        }
        result.add(feat("Ability Score Improvement",FeatureKind.GENERAL_FEAT,
                rule(RepeatPolicy.REPEATABLE,requirement(4,Map.of(),Set.of())).withBenefit(
                        new FeatBenefit.AbilityIncrease(new FeatureGrantRule.AbilityIncrease(4,20,List.of(List.of(2),List.of(1,1))),EnumSet.allOf(Ability.class)))));
        result.add(feat("Grappler",FeatureKind.GENERAL_FEAT,rule(RepeatPolicy.ONCE,
                requirement(4,Map.of(STRENGTH,13),Set.of()),requirement(4,Map.of(DEXTERITY,13),Set.of()))));
        for (String name : List.of("Archery","Defense","Great Weapon Fighting","Two-Weapon Fighting"))
            result.add(feat(name,FeatureKind.FIGHTING_STYLE_FEAT,rule(RepeatPolicy.ONCE,
                    requirement(1,Map.of(),Set.of(FeatureCapability.FIGHTING_STYLE)))));
        for (String name : List.of("Boon of Combat Prowess","Boon of Dimensional Travel","Boon of Fate",
                "Boon of Irresistible Offense","Boon of Spell Recall","Boon of the Night Spirit","Boon of Truesight")) {
            Set<FeatureCapability> capabilities = name.equals("Boon of Spell Recall")
                    ? Set.of(FeatureCapability.SPELLCASTING) : Set.of();
            result.add(feat(name,FeatureKind.EPIC_BOON_FEAT,rule(RepeatPolicy.ONCE,requirement(19,Map.of(),capabilities))));
        }
        return List.copyOf(result);
    }

    static TrainingProfile skilledTraining() {
        return new TrainingProfile(SrdCharacterCatalog.ref("training-profile","feat:Skilled"),"Skilled training",srdOriginRef("Skilled"),
                TrainingProfile.Phase.FEATURE,Map.of(),List.of(new TrainingProfile.Choice(
                SrdCharacterCatalog.ref("training-choice","feat:Skilled"),ProficiencyRank.PROFICIENT,3,
                TrainingProfile.Options.ALL_SKILLS_AND_TOOLS,Set.of())));
    }

    private static FeatureDefinition origin(String name,FeatRule rule) {
        return FeatureDefinition.feat(srdOriginRef(name),name,FeatureKind.ORIGIN_FEAT,rule);
    }
    private static FeatureDefinition feat(String name,FeatureKind kind,FeatRule rule) {
        return FeatureDefinition.feat(SrdCharacterCatalog.ref("feat",name),name,kind,rule);
    }
    private static FeatRule rule(RepeatPolicy repeat,Requirement... alternatives) {
        return new FeatRule(List.of(alternatives),repeat,Optional.empty());
    }
    private static Requirement requirement(int level,Map<Ability,Integer> scores,Set<FeatureCapability> capabilities) {
        return new Requirement(new Prerequisite(level,scores,Set.of()),Map.of(),Set.of(),capabilities);
    }
}
