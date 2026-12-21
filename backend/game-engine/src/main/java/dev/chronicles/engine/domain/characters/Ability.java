package dev.chronicles.engine.domain.characters;

public enum Ability {
    STRENGTH, DEXTERITY, CONSTITUTION, INTELLIGENCE, WISDOM, CHARISMA;

    public int score(AbilityScores scores) {
        return switch (this) {
            case STRENGTH -> scores.strength();
            case DEXTERITY -> scores.dexterity();
            case CONSTITUTION -> scores.constitution();
            case INTELLIGENCE -> scores.intelligence();
            case WISDOM -> scores.wisdom();
            case CHARISMA -> scores.charisma();
        };
    }
}
