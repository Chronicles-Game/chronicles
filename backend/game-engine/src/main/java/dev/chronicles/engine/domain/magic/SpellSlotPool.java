package dev.chronicles.engine.domain.magic;

import java.util.Objects;
import java.util.UUID;

/** One pool of same-level slots. Distinct IDs can represent different slot sources. */
public record SpellSlotPool(UUID id, int slotLevel, int capacity, int available) {
    public SpellSlotPool {
        Objects.requireNonNull(id, "id");
        if (slotLevel < 1 || capacity < 0 || available < 0 || available > capacity) {
            throw new IllegalArgumentException("Invalid spell slot pool");
        }
    }
}
