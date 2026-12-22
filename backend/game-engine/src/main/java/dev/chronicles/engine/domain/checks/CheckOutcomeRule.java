package dev.chronicles.engine.domain.checks;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import dev.chronicles.engine.domain.dice.D20RollResult;
import java.util.*;

/** Declarative Custom D&D success policy, not a registered or approved rule by itself.
 * No executable user code. A face override uses the selected effective primary D20,
 * never a discarded die, a bonus die, or the modified total.
 */
public record CheckOutcomeRule(DefinitionRef ref,String name,Set<CheckRequest.Kind> kinds,
                               Comparison comparison,Map<Integer,Outcome> faceOverrides) {
    public enum Outcome { SUCCESS, FAILURE }
    public enum Comparison {
        AT_LEAST, GREATER_THAN, AT_MOST, LESS_THAN, EQUAL, NOT_EQUAL;
        boolean matches(long total,int dc) {
            return switch(this) {
                case AT_LEAST -> total>=dc;
                case GREATER_THAN -> total>dc;
                case AT_MOST -> total<=dc;
                case LESS_THAN -> total<dc;
                case EQUAL -> total==dc;
                case NOT_EQUAL -> total!=dc;
            };
        }
    }
    public CheckOutcomeRule {
        Objects.requireNonNull(ref,"ref");
        name=DomainValidation.nonBlank(name,"rule name");
        kinds=Set.copyOf(kinds);
        if(kinds.isEmpty()) throw new IllegalArgumentException("Check rule requires at least one kind");
        Objects.requireNonNull(comparison,"comparison");
        faceOverrides=Map.copyOf(faceOverrides);
        for(int face:faceOverrides.keySet())
            if(face<1 || face>20) throw new IllegalArgumentException("Override face must be in [1,20]");
    }

    void requireKind(CheckRequest.Kind kind) {
        if(!kinds.contains(kind)) throw new IllegalArgumentException("Outcome rule is not permitted for this check kind");
    }
    boolean succeeds(CheckRequest request,D20RollResult roll) {
        requireKind(request.kind());
        var override=faceOverrides.get(roll.effectiveD20Face());
        return override!=null?override==Outcome.SUCCESS:comparison.matches(roll.total(),request.difficultyClass());
    }
}
