package dev.chronicles.engine.domain.characters;

/** Immutable HP snapshot; damage, healing and death rules will resolve separately. */
public record HitPoints(int maximum, int current, int temporary) {
    public HitPoints {
        if (maximum < 1 || current < 0 || current > maximum || temporary < 0) {
            throw new IllegalArgumentException("Invalid hit point state");
        }
    }
}
