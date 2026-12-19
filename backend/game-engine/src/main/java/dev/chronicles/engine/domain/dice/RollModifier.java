package dev.chronicles.engine.domain.dice;

import java.util.Objects;

/** A signed fixed numeric contribution with provenance. */
public record RollModifier(String source, int amount) {
    public RollModifier {
        source = Objects.requireNonNull(source, "source").strip();
        if (source.isEmpty()) throw new IllegalArgumentException("Modifier source must not be blank");
    }
}
