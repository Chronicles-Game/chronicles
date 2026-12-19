package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.Objects;
import java.util.UUID;

/** A specific creature or NPC in a campaign with its own identity and HP. */
public record CreatureInstance(UUID id, UUID campaignId, DefinitionRef definition,
                               String name, HitPoints hitPoints) {
    public CreatureInstance {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaignId, "campaignId");
        Objects.requireNonNull(definition, "definition");
        name = DomainValidation.nonBlank(name, "creature instance name");
        Objects.requireNonNull(hitPoints, "hitPoints");
    }
}
