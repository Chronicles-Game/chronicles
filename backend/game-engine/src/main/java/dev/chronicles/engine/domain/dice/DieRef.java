package dev.chronicles.engine.domain.dice;

/** Stable local reference within a result; not a globally unique roll ID. */
public record DieRef(int termIndex, int dieIndex) {
    public DieRef {
        if (termIndex < 0 || dieIndex < 0) throw new IllegalArgumentException("Negative die reference");
    }
}
