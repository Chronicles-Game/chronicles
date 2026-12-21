package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.dice.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** D&D 2024 base ability generation, before origin and other adjustments. */
public final class AbilityGeneration {
    private AbilityGeneration() {}

    private static final List<Integer> STANDARD = List.of(8, 10, 12, 13, 14, 15);
    private static final int[] COSTS = {0, 1, 2, 3, 4, 5, 7, 9};
    private static final DiceTerm GENERATION_DICE = new DiceTerm(4, 6, 1, DiceSelection.highest(3), "Ability generation");

    public static void validateStandardArray(AbilityScores assigned) {
        if (!sortedScores(assigned).equals(STANDARD)) throw new IllegalArgumentException("Invalid standard array assignment");
    }

    public static int pointBuyCost(AbilityScores assigned) {
        int cost = 0;
        for (int score : sortedScores(assigned)) {
            if (score < 8 || score > 15) throw new IllegalArgumentException("Point-buy base score must be 8-15");
            cost += COSTS[score - 8];
        }
        if (cost > 27) throw new IllegalArgumentException("Point-buy budget exceeded");
        return cost;
    }

    public static List<RollResult> rollScores(DiceService dice) {
        Objects.requireNonNull(dice, "dice");
        List<RollResult> results = new ArrayList<>(6);
        for (int i = 0; i < 6; i++) results.add(dice.roll(new DiceExpression(List.of(GENERATION_DICE), List.of())));
        return List.copyOf(results);
    }

    /** Accept only trusted roll results obtained from the authorized creation session. */
    public static void validateRolledAssignment(AbilityScores assigned, List<RollResult> results) {
        results = List.copyOf(results);
        if (results.size() != 6) throw new IllegalArgumentException("Require six ability generation rolls");
        List<Integer> totals = new ArrayList<>(6);
        for (RollResult roll : results) {
            if (!roll.expression().terms().equals(List.of(GENERATION_DICE))
                    || !roll.expression().modifiers().isEmpty() || !roll.adjustments().isEmpty()
                    || roll.dice().stream().anyMatch(die -> die.generatedFaces().size() != 1
                       || die.generatedFaces().getFirst() != die.effectiveFace())
                    || roll.total() < 3 || roll.total() > 18) {
                throw new IllegalArgumentException("Invalid ability generation roll");
            }
            totals.add(Math.toIntExact(roll.total()));
        }
        totals.sort(Integer::compareTo);
        if (!sortedScores(assigned).equals(totals)) throw new IllegalArgumentException("Scores do not match generated results");
    }

    private static List<Integer> sortedScores(AbilityScores scores) {
        Objects.requireNonNull(scores, "scores");
        return Arrays.stream(Ability.values()).map(ability -> ability.score(scores)).sorted().toList();
    }
}
