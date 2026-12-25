package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Persisted acquired rights and selected variants, keyed by occurrence, not old character state.
 * Repeated milestones can reuse a feature definition without stacking its action.
 */
public record FeatureAcquisition(Milestone milestone,Selection selection) {
    public FeatureAcquisition {
        Objects.requireNonNull(milestone,"milestone");
        Objects.requireNonNull(selection,"selection");
    }

    public record Milestone(DefinitionRef owner,int classLevel,DefinitionRef feature) {
        public Milestone {
            Objects.requireNonNull(owner,"owner");
            Objects.requireNonNull(feature,"feature");
            if (classLevel<1) throw new IllegalArgumentException("Invalid feature class level");
        }
    }

    public record Selection(Map<DefinitionRef,List<DefinitionRef>> options,Map<Ability,Integer> abilityIncreases, Optional<DefinitionRef> selectedFeat) {
        public Selection(Map<DefinitionRef,List<DefinitionRef>> options,Map<Ability,Integer> abilityIncreases) {
            this(options,abilityIncreases,Optional.empty());
        }
        public static Selection feat(DefinitionRef ref,Map<DefinitionRef,List<DefinitionRef>> options,Map<Ability,Integer> increases) {
            return new Selection(options,increases,Optional.of(ref));
        }
        public Selection {
            Map<DefinitionRef,List<DefinitionRef>> copy = new HashMap<>();
            Map.copyOf(options).forEach((ref,selected) -> copy.put(ref,List.copyOf(selected)));
            options = Map.copyOf(copy);
            abilityIncreases = Map.copyOf(abilityIncreases);
            Objects.requireNonNull(selectedFeat);
        }
        public static Selection none() { return new Selection(Map.of(),Map.of()); }
    }
}
