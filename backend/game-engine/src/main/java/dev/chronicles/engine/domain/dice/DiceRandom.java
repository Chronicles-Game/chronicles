package dev.chronicles.engine.domain.dice;

/** Source of a face in the inclusive range [1, sides]. */
@FunctionalInterface
public interface DiceRandom {
    int nextFace(int sides);
}
