package dev.chronicles.engine.domain.characters;

/** Experience and total character level. Campaign rules determine eligible levels. */
public record CharacterProgression(int level, long experiencePoints) {
    public CharacterProgression {
        if (level < 1 || experiencePoints < 0) {
            throw new IllegalArgumentException("Invalid character progression");
        }
    }
}
