package dev.chronicles.engine.domain.characters;

/** A single explicitly specified total character level. */
public record ProgressionStep(int level, long minimumExperience, int proficiencyBonus) {
    public ProgressionStep {
        if (level < 1 || minimumExperience < 0 || proficiencyBonus < 0) {
            throw new IllegalArgumentException("Invalid progression step");
        }
    }
}
