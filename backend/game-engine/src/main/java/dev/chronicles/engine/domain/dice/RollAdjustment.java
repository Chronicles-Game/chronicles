package dev.chronicles.engine.domain.dice;

import java.util.Objects;
import java.util.OptionalInt;

/** Applied, immutable audit entries. Not a player/client authorization API. */
public sealed interface RollAdjustment permits RollAdjustment.Rerolled,
        RollAdjustment.Replaced, RollAdjustment.TreatedAs, RollAdjustment.TermAdded,
        RollAdjustment.ModifierAdded, RollAdjustment.SelectionChanged {

    String source();

    private static String checkedSource(String source) {
        source = Objects.requireNonNull(source, "source").strip();
        if (source.isEmpty()) throw new IllegalArgumentException("Adjustment source must not be blank");
        return source;
    }

    static String validateSource(String source) { return checkedSource(source); }

    record Rerolled(DieRef ref, int before, int after, String source) implements RollAdjustment {
        public Rerolled {
            Objects.requireNonNull(ref, "ref");
            if (before < 1 || after < 1) throw new IllegalArgumentException("Invalid face");
            source = checkedSource(source);
        }
    }

    /** Empty previous value marks a predetermined face supplied before the roll. */
    record Replaced(DieRef ref, OptionalInt before, int after, String source) implements RollAdjustment {
        public Replaced {
            Objects.requireNonNull(ref, "ref");
            Objects.requireNonNull(before, "before");
            if (before.orElse(1) < 1 || after < 1) throw new IllegalArgumentException("Invalid face");
            source = checkedSource(source);
        }
    }

    record TreatedAs(DieRef ref, int before, int after, String source) implements RollAdjustment {
        public TreatedAs {
            Objects.requireNonNull(ref, "ref");
            if (before < 1 || after < 1) throw new IllegalArgumentException("Invalid face");
            source = checkedSource(source);
        }
    }

    record TermAdded(int termIndex, DiceTerm term) implements RollAdjustment {
        public TermAdded {
            if (termIndex < 0) throw new IllegalArgumentException("Negative term index");
            Objects.requireNonNull(term, "term");
        }
        @Override public String source() { return term.source(); }
    }

    record ModifierAdded(RollModifier modifier) implements RollAdjustment {
        public ModifierAdded { Objects.requireNonNull(modifier, "modifier"); }
        @Override public String source() { return modifier.source(); }
    }

    record SelectionChanged(int termIndex, DiceSelection before, DiceSelection after,
                            String source) implements RollAdjustment {
        public SelectionChanged {
            if (termIndex < 0) throw new IllegalArgumentException("Negative term index");
            Objects.requireNonNull(before, "before");
            Objects.requireNonNull(after, "after");
            source = checkedSource(source);
        }
    }
}
