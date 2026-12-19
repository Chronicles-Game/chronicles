package dev.chronicles.engine.domain.characters;

/** Six base scores. Rule-specific limits and ability modifiers are deferred. */
public record AbilityScores(int strength, int dexterity, int constitution,
                            int intelligence, int wisdom, int charisma) {
    public AbilityScores {
        if (strength < 1 || dexterity < 1 || constitution < 1
                || intelligence < 1 || wisdom < 1 || charisma < 1) {
            throw new IllegalArgumentException("Base ability scores must be positive");
        }
    }
}
