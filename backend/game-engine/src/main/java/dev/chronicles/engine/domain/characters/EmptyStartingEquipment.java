package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.Objects;

/** Explicit approved Custom D&D declaration: this custom class/background
 * grants neither starting items nor starting currency. Absence is not approval.
 * Actual loadout/coin choices are owned by Inventory System.
 */
public record EmptyStartingEquipment(DefinitionRef ref, String name, DefinitionRef owner)
        implements CharacterDefinition {
    public EmptyStartingEquipment {
        Objects.requireNonNull(ref, "ref");
        name = DomainValidation.nonBlank(name, "name");
        Objects.requireNonNull(owner, "owner");
    }
}
