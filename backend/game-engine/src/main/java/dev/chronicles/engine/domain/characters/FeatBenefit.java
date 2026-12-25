package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Executable benefit types; absent benefits remain unresolved, not free unlocks. */
public sealed interface FeatBenefit permits FeatBenefit.AbilityIncrease, FeatBenefit.Training, FeatBenefit.Composite {
    void validate(CharacterCatalog catalog,DefinitionRef owner);
    default Optional<AbilityIncrease> abilityBenefit() {
        return switch (this) {
            case AbilityIncrease a -> Optional.of(a);
            case Training t -> Optional.empty();
            case Composite c -> Optional.of(c.ability());
        };
    }
    default Optional<Training> trainingBenefit() {
        return switch (this) {
            case AbilityIncrease a -> Optional.empty();
            case Training t -> Optional.of(t);
            case Composite c -> Optional.of(c.training());
        };
    }
    /** Two independently validated permanent effects, committed as one feat occurrence.
     * Other combinations must be implemented explicitly, not treated as partial unlocks.
     */
    record Composite(AbilityIncrease ability,Training training) implements FeatBenefit {
        public Composite {
            Objects.requireNonNull(ability,"ability benefit");
            Objects.requireNonNull(training,"training benefit");
        }
        @Override public void validate(CharacterCatalog catalog,DefinitionRef owner) {
            ability.validate(catalog,owner);
            training.validate(catalog,owner);
        }
    }
    record AbilityIncrease(FeatureGrantRule.AbilityIncrease rule,Set<Ability> allowed) implements FeatBenefit {
        public AbilityIncrease {
            Objects.requireNonNull(rule);
            allowed = Set.copyOf(allowed);
            int count = allowed.size();
            if (allowed.isEmpty() || rule.patterns().stream().anyMatch(p -> p.size()>count))
                throw new IllegalArgumentException("Invalid feat ability choices");
        }
        @Override public void validate(CharacterCatalog catalog,DefinitionRef owner) {}
        void validateSelection(Map<Ability,Integer> increases) {
            if (!allowed.containsAll(increases.keySet())) throw new IllegalArgumentException("Unavailable feat ability");
            rule.validatePattern(increases);
        }
    }
    record Training(DefinitionRef profile) implements FeatBenefit {
        public Training { Objects.requireNonNull(profile); }
        @Override public void validate(CharacterCatalog catalog,DefinitionRef owner) {
            var definition = catalog.require(profile,TrainingProfile.class);
            if (!definition.owner().equals(owner) || definition.phase()!=TrainingProfile.Phase.FEATURE
                    || definition.fixed().isEmpty() && definition.choices().isEmpty())
                throw new IllegalArgumentException("Invalid feat training profile");
        }
    }
}
