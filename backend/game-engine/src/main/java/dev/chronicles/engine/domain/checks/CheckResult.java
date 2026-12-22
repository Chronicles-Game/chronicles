package dev.chronicles.engine.domain.checks;

import dev.chronicles.engine.domain.characters.ProficiencyRank;
import dev.chronicles.engine.domain.characters.modifiers.ModifierResolution;
import dev.chronicles.engine.domain.dice.*;
import dev.chronicles.engine.domain.rules.RuleSetRef;
import java.util.*;

/** Internal immutable result, including hidden DC and roll provenance.
 * Application must project permitted fields, not serialize this record to players.
 */
public record CheckResult(UUID campaignId,UUID subjectId,RuleSetRef rules,CheckRequest request,
                          ProficiencyRank rank,ModifierResolution modifiers,RollMode mode,
                          boolean toolSkillAdvantage,CheckService.ResolutionMethod method,
                          Optional<D20RollResult> roll) {
    public CheckResult {
        Objects.requireNonNull(campaignId); Objects.requireNonNull(subjectId); Objects.requireNonNull(rules);
        Objects.requireNonNull(request); Objects.requireNonNull(rank); Objects.requireNonNull(modifiers);
        Objects.requireNonNull(mode); Objects.requireNonNull(method); Objects.requireNonNull(roll);
        if ((method==CheckService.ResolutionMethod.ROLL)!=roll.isPresent())
            throw new IllegalArgumentException("Roll presence disagrees with resolution method");
        if (method==CheckService.ResolutionMethod.VOLUNTARY_FAILURE && request.kind()!=CheckRequest.Kind.SAVING_THROW)
            throw new IllegalArgumentException("Voluntary failure requires a saving throw");
        if (roll.isPresent() && roll.get().mode()!=mode)
            throw new IllegalArgumentException("Roll mode mismatch");
    }
    public OptionalLong total() {
        return roll.isPresent()?OptionalLong.of(roll.get().total()):OptionalLong.empty();
    }
    /** Standard check/save comparator; natural faces do not override it. */
    public boolean success() { return roll.isPresent() && roll.get().total()>=request.difficultyClass(); }
}
