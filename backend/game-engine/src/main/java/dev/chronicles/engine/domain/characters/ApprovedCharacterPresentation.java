package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import dev.chronicles.engine.domain.rules.RuleSetRef;
import java.util.*;

/** Immutable, approved presentation data. It contains no rule definitions or executable content.
 * Only a trusted server-side resolver may supply it after authorization and revision pinning.
 */
public record ApprovedCharacterPresentation(UUID campaignId, RuleSetRef rules, DefinitionRef ref,
                                             Map<DefinitionRef, DisplayText> overrides) {
    public ApprovedCharacterPresentation {
        Objects.requireNonNull(campaignId,"campaignId");
        Objects.requireNonNull(rules,"rules");
        Objects.requireNonNull(ref,"presentation ref");
        overrides = Map.copyOf(overrides);
    }

    public record DisplayText(String name, Optional<String> description) {
        public DisplayText {
            name = DomainValidation.nonBlank(name,"display name");
            Objects.requireNonNull(description,"description");
            description = description.map(text -> DomainValidation.nonBlank(text,"description"));
        }
    }
}
