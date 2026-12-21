package dev.chronicles.engine.domain.characters;

import java.util.*;

/** Explicitly supported acquisition rule, not an executor of the acquired feature.
 * No rule means unresolved. An empty rule means an intentional, choice-free unlock.
 */
public record FeatureGrantRule(List<ChoiceGroup> groups,Optional<AbilityIncrease> abilityIncrease) {
    public FeatureGrantRule {
        groups = List.copyOf(groups);
        Objects.requireNonNull(abilityIncrease,"abilityIncrease");
        if (!groups.isEmpty() && abilityIncrease.isPresent()) {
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
    public boolean requiresSelection() { return !groups.isEmpty() || abilityIncrease.isPresent(); }

    /** Explicit score patterns and caps, configurable only through approved content. */
    public record AbilityIncrease(int minimumTotalLevel,int maximumScore,List<List<Integer>> patterns) {
        public AbilityIncrease {
            if (minimumTotalLevel < 1 || maximumScore < 1) throw new IllegalArgumentException("Invalid ability increase rule");
            patterns = patterns.stream().map(p -> p.stream().sorted().toList()).toList();
            if (patterns.isEmpty() || patterns.stream().anyMatch(p -> p.isEmpty()
                    || p.size()>Ability.values().length || p.stream().anyMatch(n -> n < 1 || n >= maximumScore))) {
                throw new IllegalArgumentException("Invalid ability increase patterns");
            }
        }
        void validatePattern(Map<Ability,Integer> increases) {
            if (!patterns.contains(increases.values().stream().sorted().toList())) {
                throw new IllegalArgumentException("Invalid ability increase selection");
            }
        }
        AbilityScores apply(int level,AbilityScores before,Map<Ability,Integer> increases) {
            if (level < minimumTotalLevel) throw new IllegalArgumentException("Ability increase level prerequisite");
            validatePattern(increases);
            int[] scores = new int[Ability.values().length];
            for (Ability ability : Ability.values()) {
                int increment = increases.getOrDefault(ability,0);
                int score = Math.addExact(ability.score(before),increment);
                if (increment>0 && score>maximumScore) throw new IllegalArgumentException("Ability score cap exceeded");
                scores[ability.ordinal()] = score;
            }
            return new AbilityScores(scores[0],scores[1],scores[2],scores[3],scores[4],scores[5]);
        }
    }
}
