package dev.chronicles.engine.domain.characters;

import java.util.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.rules.RuleMode;
import dev.chronicles.engine.domain.characters.CharacterDefinition.FeatureKind;

/** Explicitly supported acquisition rule, not an executor of the acquired feature.
 * No rule means unresolved. An empty rule means an intentional, choice-free unlock.
 */
public record FeatureGrantRule(List<ChoiceGroup> groups,Optional<AbilityIncrease> abilityIncrease,Optional<FeatGrant> featGrant) {
    public FeatureGrantRule(List<ChoiceGroup> groups,Optional<AbilityIncrease> abilityIncrease) {
        this(groups,abilityIncrease,Optional.empty());
    }
    public record FeatGrant(Optional<DefinitionRef> fixedFeat,boolean legacyAsi,Set<FeatureKind> allowedKinds) {
        public FeatGrant(Optional<DefinitionRef> fixedFeat,boolean legacyAsi) {
            this(fixedFeat,legacyAsi,fixedFeat.isPresent()?Set.of(FeatureKind.ORIGIN_FEAT):allFeatKinds());
        }
        private static Set<FeatureKind> allFeatKinds() {
            var kinds = EnumSet.allOf(FeatureKind.class);
            kinds.removeIf(k -> !k.isFeat());
            return kinds;
        }
        public FeatGrant {
            Objects.requireNonNull(fixedFeat);
            allowedKinds = Set.copyOf(allowedKinds);
            if (allowedKinds.isEmpty() || allowedKinds.stream().anyMatch(k -> !k.isFeat())
                    || fixedFeat.isPresent() && !allowedKinds.equals(Set.of(FeatureKind.ORIGIN_FEAT))
                    || legacyAsi && !allowedKinds.contains(FeatureKind.GENERAL_FEAT)) {
                throw new IllegalArgumentException("Invalid feat grant categories");
            }
            if (fixedFeat.isPresent() && legacyAsi) throw new IllegalArgumentException("Conflicting feat source");
        }
    }
    public static FeatureGrantRule featChoice() { return new FeatureGrantRule(List.of(),Optional.empty(),Optional.of(new FeatGrant(Optional.empty(),false))); }
    /** Category-scoped grant for a campaign-approved source, not a client filter. */
    public static FeatureGrantRule featChoice(Set<FeatureKind> allowedKinds) {
        return new FeatureGrantRule(List.of(),Optional.empty(),Optional.of(new FeatGrant(Optional.empty(),false,allowedKinds)));
    }
    static FeatureGrantRule legacyAsiChoice() { return new FeatureGrantRule(List.of(),Optional.empty(),Optional.of(new FeatGrant(Optional.empty(),true))); }
    public static FeatureGrantRule fixedOriginFeat(DefinitionRef ref) { return new FeatureGrantRule(List.of(),Optional.empty(),Optional.of(new FeatGrant(Optional.of(ref),false))); }
    public FeatureGrantRule {
        groups = List.copyOf(groups);
        Objects.requireNonNull(abilityIncrease,"abilityIncrease");
        Objects.requireNonNull(featGrant);
        if (featGrant.isPresent() && (!groups.isEmpty() || abilityIncrease.isPresent()) || !groups.isEmpty() && abilityIncrease.isPresent()) {
            throw new IllegalArgumentException("Combined choices need an explicit ordered grant rule");
        }
        Set<UUID> ids = new HashSet<>();
        for (var group : groups) {
            if (!ids.add(group.ref().id())) throw new IllegalArgumentException("Duplicate grant choice group");
        }
    }

    public static FeatureGrantRule unlock() { return new FeatureGrantRule(List.of(),Optional.empty()); }
    public static FeatureGrantRule choices(List<ChoiceGroup> groups) {
        if (groups.isEmpty()) throw new IllegalArgumentException("Missing choice groups");
        return new FeatureGrantRule(groups,Optional.empty());
    }
    public static FeatureGrantRule abilityIncrease(AbilityIncrease rule) {
        return new FeatureGrantRule(List.of(),Optional.of(rule));
    }
    public boolean requiresSelection() { return !groups.isEmpty() || abilityIncrease.isPresent() || featGrant.isPresent(); }

    /** Explicit score patterns and caps, configurable only through approved content. */
    public record AbilityIncrease(int minimumTotalLevel,OptionalInt maximumScore,List<List<Integer>> patterns) {
        public AbilityIncrease(int minimumTotalLevel,int maximumScore,List<List<Integer>> patterns) {
            this(minimumTotalLevel,OptionalInt.of(maximumScore),patterns);
        }
        public static AbilityIncrease uncapped(int minimumTotalLevel,List<List<Integer>> patterns) {
            return new AbilityIncrease(minimumTotalLevel,OptionalInt.empty(),patterns);
        }
        public AbilityIncrease {
            Objects.requireNonNull(maximumScore,"maximum score");
            if (minimumTotalLevel < 1 || maximumScore.isPresent() && maximumScore.getAsInt() < 1) throw new IllegalArgumentException("Invalid ability increase rule");
            patterns = patterns.stream().map(p -> p.stream().sorted().toList()).toList();
            if (patterns.isEmpty() || patterns.stream().anyMatch(p -> p.isEmpty()
                    || p.size()>Ability.values().length || p.stream().anyMatch(n -> n < 1 || maximumScore.isPresent() && n >= maximumScore.getAsInt()))) {
                throw new IllegalArgumentException("Invalid ability increase patterns");
            }
        }
        void validatePattern(Map<Ability,Integer> increases) {
            if (!patterns.contains(increases.values().stream().sorted().toList())) {
                throw new IllegalArgumentException("Invalid ability increase selection");
            }
        }
        AbilityScores apply(int level,AbilityScores before,Map<Ability,Integer> increases,
                             RuleMode mode,CharacterCatalog.Source source) {
            if (level < minimumTotalLevel) throw new IllegalArgumentException("Ability increase level prerequisite");
            validatePattern(increases);
            int[] scores = new int[Ability.values().length];
            for (Ability ability : Ability.values()) {
                int increment = increases.getOrDefault(ability,0);
                int current = ability.score(before);
                int score;
                if (mode == RuleMode.STRICT_DND) {
                    int cap = maximumScore.orElseThrow(() -> new IllegalArgumentException("Strict D&D requires a defined ability cap"));
                    // A normal increase cannot reduce an already higher lawful score.
                    int applied = Math.min(increment,Math.max(0,cap-current));
                    score = Math.addExact(current,applied);
                } else {
                    score = Math.addExact(current,increment);
                    // Custom campaigns have no inherited official cap. An expressly approved
                    // custom definition may impose its own cap, enforced without truncation.
                    if (source == CharacterCatalog.Source.CAMPAIGN_CUSTOM && maximumScore.isPresent()
                            && increment > 0 && score > maximumScore.getAsInt()) {
                        throw new IllegalArgumentException("Ability score cap exceeded");
                    }
                }
                scores[ability.ordinal()] = score;
            }
            return new AbilityScores(scores[0],scores[1],scores[2],scores[3],scores[4],scores[5]);
        }
    }
}
