package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.Objects;

/** Data-driven skill definition, including future validated Homebrew skills. */
public record SkillDefinition(DefinitionRef ref, String name, Ability usualAbility) implements CharacterDefinition {
    public SkillDefinition {
        Objects.requireNonNull(ref,"ref");
        name = DomainValidation.nonBlank(name,"skill name");
        Objects.requireNonNull(usualAbility,"usualAbility");
    }
}
