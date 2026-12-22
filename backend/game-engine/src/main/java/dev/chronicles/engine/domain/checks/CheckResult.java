package dev.chronicles.engine.domain.checks;

import dev.chronicles.engine.domain.characters.ProficiencyRank;
import dev.chronicles.engine.domain.characters.modifiers.ModifierResolution;
import dev.chronicles.engine.domain.dice.*;
import dev.chronicles.engine.domain.rules.RuleSetRef;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;

/** Internal immutable result, including hidden DC and roll provenance.
 * Application must project permitted fields, not serialize this record to players.
 */
public record CheckResult(UUID campaignId,UUID subjectId,RuleSetRef rules,CheckRequest request,
                          ProficiencyRank rank,ModifierResolution modifiers,RollMode mode,
                          boolean toolSkillAdvantage,CheckService.ResolutionMethod method,
                          Optional<D20RollResult> roll,Optional<CheckOutcomeRule> outcomeRule) {
    public CheckResult(UUID campaignId,UUID subjectId,RuleSetRef rules,CheckRequest request,
                       ProficiencyRank rank,ModifierResolution modifiers,RollMode mode,
                       boolean toolSkillAdvantage,CheckService.ResolutionMethod method,Optional<D20RollResult> roll) {
        this(campaignId,subjectId,rules,request,rank,modifiers,mode,toolSkillAdvantage,method,roll,Optional.empty());
    }
    public CheckResult {
        Objects.requireNonNull(campaignId); Objects.requireNonNull(subjectId); Objects.requireNonNull(rules);
        Objects.requireNonNull(request); Objects.requireNonNull(rank); Objects.requireNonNull(modifiers);
        Objects.requireNonNull(mode); Objects.requireNonNull(method); Objects.requireNonNull(roll);
        Objects.requireNonNull(outcomeRule);
        if (!request.outcomeRule().equals(outcomeRule.map(CheckOutcomeRule::ref)))
            throw new IllegalArgumentException("Resolved outcome rule does not match request");
        if (outcomeRule.isPresent()) {
            if (rules.mode()!=RuleMode.CUSTOM_DND)
                throw new IllegalArgumentException("Strict D&D cannot use custom check outcome rules");
            outcomeRule.get().requireKind(request.kind());
        }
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
    /** Standard comparison unless an exact custom outcome rule was resolved before rolling.
     * Non-roll failures remain failures; a rule cannot synthesize a die face.
     */
    public boolean success() {
        if(roll.isEmpty()) return false;
        var result=roll.get();
        return outcomeRule.isPresent()?outcomeRule.get().succeeds(request,result)
                :result.total()>=request.difficultyClass();
    }
}
