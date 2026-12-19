package dev.chronicles.engine.domain.dice;

import java.security.SecureRandom;

/** Server-side, uniform random faces. No client-controlled seed. */
public final class SecureDiceRandom implements DiceRandom {
    private final SecureRandom random = new SecureRandom();

    @Override
    public int nextFace(int sides) {
        if (sides < 2) throw new IllegalArgumentException("A die must have at least two sides");
        return random.nextInt(sides) + 1;
    }
}
