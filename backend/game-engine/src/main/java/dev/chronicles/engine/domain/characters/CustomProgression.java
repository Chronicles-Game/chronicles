package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.List;
import java.util.Objects;

/** Structured progression definition; no executable user code or implicit extrapolation. */
public record CustomProgression(DefinitionRef ref, List<ProgressionStep> steps) {
    public CustomProgression {
        Objects.requireNonNull(ref, "ref");
        steps = List.copyOf(steps);
        if (steps.isEmpty() || steps.getFirst().minimumExperience() != 0) {
            throw new IllegalArgumentException("Progression must start at level 1 with zero XP");
        }
        long previous = -1;
        for (int i = 0; i < steps.size(); i++) {
            ProgressionStep step = steps.get(i);
            if (step.level() != i + 1 || step.minimumExperience() <= previous) {
                throw new IllegalArgumentException("Require consecutive levels and increasing XP thresholds");
            }
            previous = step.minimumExperience();
        }
    }
}
