package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.*;

/** Catalog identity for a proficiency target or an explicit equipment group. */
public record TrainingDefinition(DefinitionRef ref,String name,Kind kind,Set<DefinitionRef> groups)
        implements CharacterDefinition {
    public enum Kind { WEAPON, WEAPON_GROUP, ARMOR, TOOL, TOOL_GROUP, SAVING_THROW }
    public TrainingDefinition {
        Objects.requireNonNull(ref,"ref");
        name = DomainValidation.nonBlank(name,"training name");
        Objects.requireNonNull(kind,"kind");
        groups = Set.copyOf(groups);
        if (!groups.isEmpty() && kind != Kind.WEAPON && kind != Kind.TOOL) {
            throw new IllegalArgumentException("Only individual equipment can belong to training groups");
        }
    }
    void validate(CharacterCatalog catalog) {
        for (var group : groups) {
            var parent = catalog.require(group,TrainingDefinition.class);
            if (parent.kind() != (kind == Kind.WEAPON ? Kind.WEAPON_GROUP : Kind.TOOL_GROUP))
                throw new IllegalArgumentException("Incompatible training group");
        }
    }
}
