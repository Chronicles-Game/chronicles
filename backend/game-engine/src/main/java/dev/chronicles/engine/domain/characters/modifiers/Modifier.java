package dev.chronicles.engine.domain.characters.modifiers;

import dev.chronicles.engine.domain.dice.DiceTerm;
import java.util.Objects;

/** A resolved declarative contribution from a trusted source bundle. */
public sealed interface Modifier permits Modifier.Numeric, Modifier.RollTrait, Modifier.ExtraDice {
    String id();
    ModifierTarget target();
    ModifierCondition condition();

    enum Operation { ADD, SET_BASE, MINIMUM, MAXIMUM }
    enum Trait { ADVANTAGE, DISADVANTAGE }

    /** Explicit SET_BASE priority; other operations have no priority. Values are signed. */
    record Numeric(String id, ModifierTarget target, ModifierCondition condition,
                   Operation operation, int amount, int priority) implements Modifier {
        public Numeric {
            id = ModifierTarget.key(id);
            Objects.requireNonNull(target, "target");
            Objects.requireNonNull(condition, "condition");
            Objects.requireNonNull(operation, "operation");
            if (operation != Operation.SET_BASE && priority != 0) {
                throw new IllegalArgumentException("Only a base replacement has precedence");
            }
            if (target.kind() == ModifierTarget.Kind.D20 && operation != Operation.ADD) {
                throw new IllegalArgumentException("D20 numeric contributions must be additive");
            }
        }
    }
    record RollTrait(String id, ModifierTarget target, ModifierCondition condition, Trait trait) implements Modifier {
        public RollTrait {
            id = ModifierTarget.key(id);
            requireD20(target);
            Objects.requireNonNull(condition, "condition");
            Objects.requireNonNull(trait, "trait");
        }
    }
    /** Describes extra dice; no randomness is consumed by the modifier system. */
    record ExtraDice(String id, ModifierTarget target, ModifierCondition condition, DiceTerm term) implements Modifier {
        public ExtraDice {
            id = ModifierTarget.key(id);
            requireD20(target);
            Objects.requireNonNull(condition, "condition");
            Objects.requireNonNull(term, "term");
        }
    }

    private static void requireD20(ModifierTarget target) {
        if (Objects.requireNonNull(target, "target").kind() != ModifierTarget.Kind.D20) {
            throw new IllegalArgumentException("Roll contribution requires a D20 target");
        }
    }
}
