package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Structured prerequisite and repetition metadata, not an acquisition or an effect.
 * Requirements within an alternative are ANDed; the alternatives are ORed.
 * Unconditional means one explicit empty requirement, never an empty OR list.
 */
public record FeatRule(List<Requirement> alternatives, RepeatPolicy repeatPolicy, Optional<Variant> variant, Optional<FeatBenefit> benefit) {
    public FeatRule(List<Requirement> alternatives, RepeatPolicy repeatPolicy, Optional<Variant> variant) {
        this(alternatives,repeatPolicy,variant,Optional.empty());
    }
    public FeatRule withBenefit(FeatBenefit value) {
        return new FeatRule(alternatives,repeatPolicy,variant,Optional.of(value));
    }
    public enum RepeatPolicy { ONCE, REPEATABLE, DISTINCT_VARIANT }

    /** Family ID is a logical grouping token, not a second catalog definition.
     * The choice is an actual catalog reference (e.g. a spell-list class).
     * Each family/choice pair has exactly one feat definition.
     */
    public record Variant(UUID familyId, DefinitionRef choice) {
        public Variant {
            Objects.requireNonNull(familyId,"familyId");
            Objects.requireNonNull(choice,"choice");
        }
    }

    public record Requirement(Prerequisite common, Map<DefinitionRef,Integer> minimumClassLevels,
                              Set<DefinitionRef> requiredProficiencies, Set<FeatureCapability> capabilities) {
        public Requirement {
            Objects.requireNonNull(common,"common");
            minimumClassLevels = Map.copyOf(minimumClassLevels);
            if (minimumClassLevels.values().stream().anyMatch(n -> n < 1))
                throw new IllegalArgumentException("Invalid feat class level requirement");
            requiredProficiencies = Set.copyOf(requiredProficiencies);
            capabilities = Set.copyOf(capabilities);
        }
        public static Requirement none() {
            return new Requirement(Prerequisite.none(),Map.of(),Set.of(),Set.of());
        }
        void validate(CharacterCatalog catalog,DefinitionRef owner) {
            common.requiredFeatures().forEach(ref -> {
                catalog.require(ref,FeatureDefinition.class);
                if (owner.equals(ref)) throw new IllegalArgumentException("Feat cannot require itself");
            });
            minimumClassLevels.forEach((ref,level) -> {
                if (level > catalog.require(ref,ClassDefinition.class).maximumClassLevel())
                    throw new IllegalArgumentException("Feat class level requirement exceeds class progression");
            });
            requiredProficiencies.forEach(ref -> ProficiencyState.validateTarget(catalog,ref,ProficiencyRank.PROFICIENT));
        }
    }

    public FeatRule {
        alternatives = List.copyOf(alternatives);
        if (alternatives.isEmpty() || new HashSet<>(alternatives).size()!=alternatives.size())
            throw new IllegalArgumentException("Feat requires distinct prerequisite alternatives");
        Objects.requireNonNull(repeatPolicy,"repeatPolicy");
        Objects.requireNonNull(variant,"variant");
        Objects.requireNonNull(benefit,"benefit");
        if ((repeatPolicy == RepeatPolicy.DISTINCT_VARIANT) != variant.isPresent())
            throw new IllegalArgumentException("Distinct-variant feat requires exactly one variant identity");
    }
    public static FeatRule once() {
        return new FeatRule(List.of(Requirement.none()),RepeatPolicy.ONCE,Optional.empty());
    }
    void validate(CharacterCatalog catalog,DefinitionRef owner) {
        alternatives.forEach(requirement -> requirement.validate(catalog,owner));
        variant.ifPresent(v -> catalog.require(v.choice(),CharacterDefinition.class));
        benefit.ifPresent(b -> b.validate(catalog,owner));
    }
}
