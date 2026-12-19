package dev.chronicles.engine.domain.dice;

/**
 * Technical resource limits, not campaign rules. Draw and adjustment budgets
 * are cumulative for a single roll lineage; the application must additionally
 * enforce command-level budgets, authorization and replay protection.
 */
public record DiceLimits(int maxSides, int maxDice, int maxDraws, int maxAdjustments,
                         int maxTerms, int maxModifiers) {
    public DiceLimits {
        if (maxSides < 2 || maxDice < 1 || maxDraws < 1 || maxAdjustments < 0
                || maxTerms < 1 || maxModifiers < 0) {
            throw new IllegalArgumentException("Invalid dice limits");
        }
    }

    public static DiceLimits defaults() {
        return new DiceLimits(Integer.MAX_VALUE, 1_000, 2_000, 1_000, 1_000, 1_000);
    }
}
