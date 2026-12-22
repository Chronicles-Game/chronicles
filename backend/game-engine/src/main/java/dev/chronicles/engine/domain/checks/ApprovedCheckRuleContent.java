package dev.chronicles.engine.domain.checks;

import dev.chronicles.engine.domain.rules.RuleSetRef;
import java.util.*;

/** Trusted input from the future authorized rules catalog. A structural record is
 * not proof of approval; the owning service authenticates, approves and pins it.
 */
public record ApprovedCheckRuleContent(UUID campaignId,RuleSetRef rules,List<CheckOutcomeRule> definitions) {
    public ApprovedCheckRuleContent {
        Objects.requireNonNull(campaignId,"campaignId");
        Objects.requireNonNull(rules,"rules");
        definitions=List.copyOf(definitions);
    }
}
