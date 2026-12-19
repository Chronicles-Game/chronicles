package dev.chronicles.engine.domain.dice;

import java.util.List;

/**
 * Raw, already resolved dice faces. The future dice service chooses permitted
 * dice, generates authoritative results and applies modifiers/advantage.
 */
public record DiceRoll(int sides, List<Integer> faces) {
    public DiceRoll {
        if (sides < 2) throw new IllegalArgumentException("A die must have at least two sides");
        faces = List.copyOf(faces);
        if (faces.isEmpty()) throw new IllegalArgumentException("At least one face is required");
        for (int face : faces) {
            if (face < 1 || face > sides) throw new IllegalArgumentException("Die face out of range");
        }
    }
}
