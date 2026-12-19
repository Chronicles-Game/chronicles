package dev.chronicles.engine.domain.inventory;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.Objects;

/** Catalog header; equipment and mechanical properties are added with item rules. */
public record ItemDefinition(DefinitionRef ref, String name) {
    public ItemDefinition {
        Objects.requireNonNull(ref, "ref");
        name = DomainValidation.nonBlank(name, "item name");
    }
}
