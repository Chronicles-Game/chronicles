package dev.chronicles.engine.domain.combat;

/** A one-based round and zero-based cursor into an already resolved initiative order. */
public record TurnState(int round, int participantIndex) {
    public TurnState {
        if (round < 1 || participantIndex < 0) {
            throw new IllegalArgumentException("Invalid turn state");
        }
    }
}
