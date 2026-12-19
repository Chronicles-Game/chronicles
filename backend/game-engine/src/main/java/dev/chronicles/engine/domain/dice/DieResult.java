package dev.chronicles.engine.domain.dice;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * Genuine generated faces in chronological order and the current effective face.
 * No generated faces means that an authorized predetermined value was used.
 * Replacements and treatments are not random draws.
 */
public record DieResult(DieRef ref, int sides, List<Integer> generatedFaces, int effectiveFace) {
    public DieResult {
        Objects.requireNonNull(ref, "ref");
        generatedFaces = List.copyOf(generatedFaces);
        if (sides < 2) throw new IllegalArgumentException("A die must have at least two sides");
        validateFace(effectiveFace, sides);
        for (int face : generatedFaces) validateFace(face, sides);
    }

    static void validateFace(int face, int sides) {
        if (face < 1 || face > sides) throw new IllegalArgumentException("Die face out of range");
    }

    public OptionalInt originalGeneratedFace() {
        return generatedFaces.isEmpty() ? OptionalInt.empty() : OptionalInt.of(generatedFaces.getFirst());
    }

    public OptionalInt lastGeneratedFace() {
        return generatedFaces.isEmpty() ? OptionalInt.empty() : OptionalInt.of(generatedFaces.getLast());
    }

    DieResult rerolled(int face) {
        var next = new ArrayList<>(generatedFaces);
        next.add(face);
        return new DieResult(ref, sides, next, face);
    }

    DieResult withEffectiveFace(int face) {
        return new DieResult(ref, sides, generatedFaces, face);
    }
}
