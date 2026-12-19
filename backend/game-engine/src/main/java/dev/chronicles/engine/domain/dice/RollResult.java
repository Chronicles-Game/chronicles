package dev.chronicles.engine.domain.dice;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable mechanical result. Selected dice and totals are derived, never
 * accepted as arbitrary client-supplied numbers.
 */
public record RollResult(DiceExpression expression, List<DieResult> dice,
                         List<RollAdjustment> adjustments) {
    public RollResult {
        Objects.requireNonNull(expression, "expression");
        dice = List.copyOf(dice);
        adjustments = List.copyOf(adjustments);
        long expectedCount = expression.terms().stream().mapToLong(DiceTerm::count).sum();
        if (expectedCount != dice.size()) throw new IllegalArgumentException("Dice count does not match expression");
        int index = 0;
        for (int t = 0; t < expression.terms().size(); t++) {
            DiceTerm term = expression.terms().get(t);
            for (int d = 0; d < term.count(); d++) {
                DieResult die = dice.get(index++);
                if (!die.ref().equals(new DieRef(t, d)) || die.sides() != term.sides()) {
                    throw new IllegalArgumentException("Die does not match expression");
                }
            }
        }
    }

    public DieResult die(DieRef ref) {
        return dice.get(indexOf(ref));
    }

    int indexOf(DieRef ref) {
        Objects.requireNonNull(ref, "ref");
        if (ref.termIndex() >= expression.terms().size()
                || ref.dieIndex() >= expression.terms().get(ref.termIndex()).count()) {
            throw new IllegalArgumentException("Unknown die reference: " + ref);
        }
        int offset = 0;
        for (int i = 0; i < ref.termIndex(); i++) offset += expression.terms().get(i).count();
        return offset + ref.dieIndex();
    }

    /**
     * Selection is recalculated from effective faces. Ties keep the earlier
     * original index; returned dice are always in original request order.
     */
    public List<DieResult> selectedDice() {
        var selected = new ArrayList<DieResult>();
        int offset = 0;
        for (DiceTerm term : expression.terms()) {
            List<DieResult> group = dice.subList(offset, offset + term.count());
            offset += term.count();
            var selection = term.selection();
            if (selection.mode() == DiceSelection.Mode.ALL) {
                selected.addAll(group);
                continue;
            }
            Set<Integer> indices;
            if (selection.mode() == DiceSelection.Mode.EXPLICIT) {
                indices = new HashSet<>(selection.indices());
            } else {
                Comparator<DieResult> byFace = Comparator.comparingInt(DieResult::effectiveFace);
                if (selection.mode() == DiceSelection.Mode.HIGHEST) byFace = byFace.reversed();
                // Explicit tie-break avoids depending on sort implementation.
                byFace = byFace.thenComparingInt(die -> die.ref().dieIndex());
                indices = new HashSet<>();
                group.stream().sorted(byFace).limit(selection.count())
                        .forEach(die -> indices.add(die.ref().dieIndex()));
            }
            for (var die : group) if (indices.contains(die.ref().dieIndex())) selected.add(die);
        }
        return List.copyOf(selected);
    }

    public long total() {
        long total = 0;
        for (var die : selectedDice()) {
            int sign = expression.terms().get(die.ref().termIndex()).sign();
            total = Math.addExact(total, (long) sign * die.effectiveFace());
        }
        for (var modifier : expression.modifiers()) total = Math.addExact(total, modifier.amount());
        return total;
    }

    public long generatedDraws() {
        return dice.stream().mapToLong(d -> d.generatedFaces().size()).sum();
    }
}
