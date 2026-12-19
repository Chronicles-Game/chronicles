package dev.chronicles.engine.domain.dice;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * Pure Java mechanics. Only trusted rule/application services may call the
 * adjustment operations. This class neither grants rerolls nor spends resources,
 * determines success/criticals, persists rolls, or authorizes client requests.
 */
public final class DiceService {
    private final DiceRandom random;
    private final DiceLimits limits;

    public DiceService() { this(new SecureDiceRandom()); }
    public DiceService(DiceRandom random) { this(random, DiceLimits.defaults()); }
    public DiceService(DiceRandom random, DiceLimits limits) {
        this.random = Objects.requireNonNull(random, "random");
        this.limits = Objects.requireNonNull(limits, "limits");
    }

    public RollResult roll(DiceExpression expression) {
        return rollInternal(expression, Map.of(), "");
    }

    /**
     * Supplies authorized prior faces before any new randomness is generated.
     * The caller validates the prior roll's provenance, availability, use,
     * timing and actual scope of the substitution.
     */
    public RollResult rollWithPredetermined(DiceExpression expression,
                                            Map<DieRef, Integer> predetermined,
                                            String source) {
        return rollInternal(expression, Map.copyOf(predetermined), RollAdjustment.validateSource(source));
    }

    private RollResult rollInternal(DiceExpression expression, Map<DieRef, Integer> predetermined, String source) {
        long count = validateExpression(expression);
        for (var entry : predetermined.entrySet()) {
            DieRef ref = entry.getKey();
            if (ref.termIndex() >= expression.terms().size()) throw new IllegalArgumentException("Unknown term");
            DiceTerm term = expression.terms().get(ref.termIndex());
            if (ref.dieIndex() >= term.count()) throw new IllegalArgumentException("Unknown die");
            DieResult.validateFace(entry.getValue(), term.sides());
        }
        validateBudgets(count - predetermined.size(), predetermined.size());
        var dice = new ArrayList<DieResult>();
        var adjustments = new ArrayList<RollAdjustment>();
        for (int i = 0; i < expression.terms().size(); i++) {
            dice.addAll(generateTerm(expression.terms().get(i), i, predetermined, source, adjustments));
        }
        return finish(expression, dice, adjustments);
    }

    /** Standard D20 Test dice selection; no success/critical determination. */
    public D20RollResult rollD20(RollMode mode, List<DiceTerm> extraTerms,
                                 List<RollModifier> modifiers) {
        Objects.requireNonNull(mode, "mode");
        var terms = new ArrayList<DiceTerm>();
        terms.add(mode.primaryTerm());
        terms.addAll(List.copyOf(extraTerms));
        return new D20RollResult(mode, roll(new DiceExpression(terms, modifiers)));
    }

    /**
     * Generate a new face for each explicitly referenced die. Validate the
     * entire request before drawing. All new faces are used, even if worse.
     */
    public RollResult reroll(RollResult result, List<DieRef> refs, String source) {
        validateExisting(result);
        source = RollAdjustment.validateSource(source);
        refs = List.copyOf(refs);
        if (refs.isEmpty() || new HashSet<>(refs).size() != refs.size()) {
            throw new IllegalArgumentException("Reroll needs distinct die references");
        }
        for (var ref : refs) result.indexOf(ref);
        validateBudgets(Math.addExact(result.generatedDraws(), refs.size()),
                (long) result.adjustments().size() + refs.size());
        var dice = new ArrayList<>(result.dice());
        var adjustments = new ArrayList<>(result.adjustments());
        for (var ref : refs) {
            int index = result.indexOf(ref);
            DieResult previous = dice.get(index);
            int face = draw(previous.sides());
            dice.set(index, previous.rerolled(face));
            adjustments.add(new RollAdjustment.Rerolled(ref, previous.effectiveFace(), face, source));
        }
        return finish(result.expression(), dice, adjustments);
    }

    /** Authorized replacement with a supplied face. Does not draw randomness. */
    public RollResult replace(RollResult result, DieRef ref, int face, String source) {
        return changeFace(result, ref, face, source, false);
    }

    /** Authorized change in effective value only. Does not alter generated faces. */
    public RollResult treatAs(RollResult result, DieRef ref, int face, String source) {
        return changeFace(result, ref, face, source, true);
    }

    private RollResult changeFace(RollResult result, DieRef ref, int face, String source, boolean treatment) {
        validateExisting(result);
        source = RollAdjustment.validateSource(source);
        int index = result.indexOf(ref);
        DieResult previous = result.dice().get(index);
        DieResult.validateFace(face, previous.sides());
        validateBudgets(result.generatedDraws(), (long) result.adjustments().size() + 1);
        var dice = new ArrayList<>(result.dice());
        var adjustments = new ArrayList<>(result.adjustments());
        dice.set(index, previous.withEffectiveFace(face));
        adjustments.add(treatment
                ? new RollAdjustment.TreatedAs(ref, previous.effectiveFace(), face, source)
                : new RollAdjustment.Replaced(ref, OptionalInt.of(previous.effectiveFace()), face, source));
        return finish(result.expression(), dice, adjustments);
    }

    /** Adds a new signed group without repeating any existing random draws. */
    public RollResult appendTerm(RollResult result, DiceTerm term) {
        validateExisting(result);
        var terms = new ArrayList<>(result.expression().terms());
        terms.add(Objects.requireNonNull(term, "term"));
        var expression = new DiceExpression(terms, result.expression().modifiers());
        validateExpression(expression);
        validateBudgets(Math.addExact(result.generatedDraws(), term.count()),
                (long) result.adjustments().size() + 1);
        var dice = new ArrayList<>(result.dice());
        var adjustments = new ArrayList<>(result.adjustments());
        int index = terms.size() - 1;
        dice.addAll(generateTerm(term, index, Map.of(), "", adjustments));
        adjustments.add(new RollAdjustment.TermAdded(index, term));
        return finish(expression, dice, adjustments);
    }

    public RollResult appendModifier(RollResult result, RollModifier modifier) {
        validateExisting(result);
        var modifiers = new ArrayList<>(result.expression().modifiers());
        modifiers.add(Objects.requireNonNull(modifier, "modifier"));
        var expression = new DiceExpression(result.expression().terms(), modifiers);
        validateExpression(expression);
        validateBudgets(result.generatedDraws(), (long) result.adjustments().size() + 1);
        var adjustments = new ArrayList<>(result.adjustments());
        adjustments.add(new RollAdjustment.ModifierAdded(modifier));
        return finish(expression, result.dice(), adjustments);
    }

    /** Changes selection in one group, retaining the same rolled faces. */
    public RollResult select(RollResult result, int termIndex, DiceSelection selection, String source) {
        validateExisting(result);
        source = RollAdjustment.validateSource(source);
        if (termIndex < 0 || termIndex >= result.expression().terms().size()) {
            throw new IllegalArgumentException("Unknown term index");
        }
        var terms = new ArrayList<>(result.expression().terms());
        var previous = terms.get(termIndex);
        terms.set(termIndex, previous.withSelection(selection));
        validateBudgets(result.generatedDraws(), (long) result.adjustments().size() + 1);
        var adjustments = new ArrayList<>(result.adjustments());
        adjustments.add(new RollAdjustment.SelectionChanged(termIndex, previous.selection(), selection, source));
        return finish(new DiceExpression(terms, result.expression().modifiers()), result.dice(), adjustments);
    }

    private List<DieResult> generateTerm(DiceTerm term, int termIndex, Map<DieRef, Integer> predetermined,
                                         String source, List<RollAdjustment> adjustments) {
        var generated = new ArrayList<Integer>();
        for (int i = 0; i < term.count(); i++) {
            if (!predetermined.containsKey(new DieRef(termIndex, i))) generated.add(draw(term.sides()));
        }
        // Preserve the existing domain type for genuinely generated raw faces.
        var raw = generated.isEmpty() ? List.<Integer>of() : new DiceRoll(term.sides(), generated).faces();
        var dice = new ArrayList<DieResult>();
        int drawIndex = 0;
        for (int i = 0; i < term.count(); i++) {
            var ref = new DieRef(termIndex, i);
            Integer supplied = predetermined.get(ref);
            if (supplied != null) {
                dice.add(new DieResult(ref, term.sides(), List.of(), supplied));
                adjustments.add(new RollAdjustment.Replaced(ref, OptionalInt.empty(), supplied, source));
            } else {
                int face = raw.get(drawIndex++);
                dice.add(new DieResult(ref, term.sides(), List.of(face), face));
            }
        }
        return dice;
    }

    private int draw(int sides) {
        int face = random.nextFace(sides);
        if (face < 1 || face > sides) throw new IllegalStateException("Random source returned an invalid face");
        return face;
    }

    private long validateExpression(DiceExpression expression) {
        Objects.requireNonNull(expression, "expression");
        if (expression.terms().size() > limits.maxTerms() || expression.modifiers().size() > limits.maxModifiers()) {
            throw new IllegalArgumentException("Expression exceeds configured limits");
        }
        long count = 0;
        for (var term : expression.terms()) {
            if (term.sides() > limits.maxSides()) throw new IllegalArgumentException("Die exceeds configured side limit");
            count += term.count();
            if (count > limits.maxDice()) throw new IllegalArgumentException("Too many dice");
        }
        return count;
    }

    private void validateExisting(RollResult result) {
        Objects.requireNonNull(result, "result");
        validateExpression(result.expression());
        validateBudgets(result.generatedDraws(), result.adjustments().size());
    }

    private void validateBudgets(long draws, long adjustments) {
        if (draws > limits.maxDraws() || adjustments > limits.maxAdjustments()) {
            throw new IllegalArgumentException("Roll operation exceeds configured budget");
        }
    }

    private RollResult finish(DiceExpression expression, List<DieResult> dice, List<RollAdjustment> adjustments) {
        var result = new RollResult(expression, dice, adjustments);
        // Check the arithmetic before returning a result.
        result.total();
        return result;
    }
}
