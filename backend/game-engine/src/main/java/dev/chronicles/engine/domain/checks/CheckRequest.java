package dev.chronicles.engine.domain.checks;

import dev.chronicles.engine.domain.characters.Ability;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Resolved action context. The owning rule/DM service selects ability, relevant
 * skill/tool and DC before rolling. A skill may legitimately use another ability.
 * Not a public command DTO; numeric DC is not restricted to the example table.
 */
public record CheckRequest(Kind kind,Ability ability,Optional<DefinitionRef> skill,
                           Optional<DefinitionRef> tool,int difficultyClass,Optional<DefinitionRef> outcomeRule) {
    public CheckRequest(Kind kind,Ability ability,Optional<DefinitionRef> skill,
                        Optional<DefinitionRef> tool,int difficultyClass) {
        this(kind,ability,skill,tool,difficultyClass,Optional.empty());
    }
    public enum Kind { ABILITY_CHECK, SAVING_THROW }
    public CheckRequest {
        Objects.requireNonNull(kind); Objects.requireNonNull(ability);
        Objects.requireNonNull(skill); Objects.requireNonNull(tool); Objects.requireNonNull(outcomeRule);
        if (kind==Kind.SAVING_THROW && (skill.isPresent() || tool.isPresent()))
            throw new IllegalArgumentException("Saving throws do not use skill or tool proficiency");
    }
}
