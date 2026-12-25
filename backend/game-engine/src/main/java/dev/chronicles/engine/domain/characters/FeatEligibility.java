package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Read-only prerequisite and repeatability inspection on trusted engine state.
 * This does NOT authorize a feat award, apply a benefit, or permit bypassing
 * CharacterCreationPipeline/FeatureAdvancement blockers. The owning acquisition
 * service must establish grant source, choices, effects and state version.
 */
public final class FeatEligibility {
    private FeatEligibility() {}

    public enum Status { MEETS_PREREQUISITES, PREREQUISITES_NOT_MET, ALREADY_ACQUIRED, UNRESOLVED_RULE }
    public enum Missing { LEVEL, ABILITY, CLASS_LEVEL, FEATURE, PROFICIENCY, CAPABILITY }

    /** Established character state; acquired refs must come from the engine's
     * acquisition ledger, not catalog declarations, UI or AI supplied claims.
     * Prospective advancement/creation context must be assembled by its owning service.
     */
    public record Context(ClassLevels levels, AbilityScores abilities, ProficiencyState proficiencies,
                          Set<DefinitionRef> acquiredFeatures) {
        public Context {
            Objects.requireNonNull(levels,"levels");
            Objects.requireNonNull(abilities,"abilities");
            Objects.requireNonNull(proficiencies,"proficiencies");
            acquiredFeatures = Set.copyOf(acquiredFeatures);
        }
    }

    /** Missing predicates per alternative, in the same order as the definition.
     * An empty set for at least one alternative means its requirements are met.
     * Repetition/unknown rules are reported separately.
     */
    public record Assessment(Status status,List<Set<Missing>> missingByAlternative) {
        public Assessment {
            Objects.requireNonNull(status,"status");
            missingByAlternative = missingByAlternative.stream().map(Set::copyOf).toList();
        }
    }

    public static Assessment inspect(Campaign campaign, CharacterCatalog catalog, DefinitionRef featRef, Context context) {
        Objects.requireNonNull(catalog,"catalog").validateScope(campaign);
        Objects.requireNonNull(context,"context");
        int totalLevel = context.levels().totalLevel();
        if (totalLevel > campaign.settings().maxCharacterLevel())
            throw new IllegalArgumentException("Feat context exceeds campaign character level cap");
        context.levels().validate(catalog,totalLevel);
        context.proficiencies().validate(catalog);
        Set<FeatureCapability> capabilities = EnumSet.noneOf(FeatureCapability.class);
        for (DefinitionRef ref : context.acquiredFeatures())
            capabilities.addAll(catalog.require(ref,FeatureDefinition.class).capabilities());
        var feat = catalog.require(featRef,FeatureDefinition.class);
        if (!feat.kind().isFeat()) throw new IllegalArgumentException("Definition is not a feat");
        if (feat.featRule().isEmpty()) return new Assessment(Status.UNRESOLVED_RULE,List.of());
        FeatRule rule = feat.featRule().get();
        if (rule.repeatPolicy()!=FeatRule.RepeatPolicy.REPEATABLE && context.acquiredFeatures().contains(featRef))
            return new Assessment(Status.ALREADY_ACQUIRED,List.of());
        List<Set<Missing>> missing = new ArrayList<>();
        for (var requirement : rule.alternatives()) {
            Set<Missing> failures = EnumSet.noneOf(Missing.class);
            Prerequisite common = requirement.common();
            if (totalLevel < common.minimumLevel()) failures.add(Missing.LEVEL);
            if (common.minimumScores().entrySet().stream().anyMatch(e -> e.getKey().score(context.abilities()) < e.getValue()))
                failures.add(Missing.ABILITY);
            if (!context.acquiredFeatures().containsAll(common.requiredFeatures())) failures.add(Missing.FEATURE);
            if (requirement.minimumClassLevels().entrySet().stream().anyMatch(e -> context.levels().entries().stream()
                    .noneMatch(entry -> entry.characterClass().equals(e.getKey()) && entry.level() >= e.getValue())))
                failures.add(Missing.CLASS_LEVEL);
            if (requirement.requiredProficiencies().stream().anyMatch(ref ->
                    context.proficiencies().rank(catalog,ref).ordinal() < ProficiencyRank.PROFICIENT.ordinal()))
                failures.add(Missing.PROFICIENCY);
            if (!capabilities.containsAll(requirement.capabilities())) failures.add(Missing.CAPABILITY);
            missing.add(failures);
        }
        return new Assessment(missing.stream().anyMatch(Set::isEmpty) ? Status.MEETS_PREREQUISITES
                : Status.PREREQUISITES_NOT_MET,missing);
    }
}
