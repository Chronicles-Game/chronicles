package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** One applicable training rank per specific catalog revision; not an additive stack. */
public record SkillProficiencies(Map<DefinitionRef,ProficiencyRank> ranks) {
    public SkillProficiencies {
        ranks = Map.copyOf(ranks);
        Set<UUID> ids = new HashSet<>();
        for (DefinitionRef ref : ranks.keySet()) {
            if (!ids.add(ref.id())) throw new IllegalArgumentException("Duplicate skill identity");
        }
    }

    public int modifier(SkillDefinition skill, AbilityScores scores, int bonus) {
        return modifier(skill,scores,skill.usualAbility(),bonus);
    }

    public int modifier(SkillDefinition skill, AbilityScores scores, Ability chosenAbility, int bonus) {
        Objects.requireNonNull(skill,"skill");
        if (!ranks.containsKey(skill.ref()) && ranks.keySet().stream().anyMatch(r -> r.id().equals(skill.ref().id()))) {
            throw new IllegalArgumentException("Skill revision mismatch");
        }
        return CharacterStatistics.testModifier(scores,chosenAbility,bonus,ranks.getOrDefault(skill.ref(),ProficiencyRank.NONE));
    }
}
