package dev.chronicles.engine.domain.effects;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.Objects;
import java.util.UUID;

/** One applied effect identified independently from its target or definition. */
public record ActiveEffect(UUID id, UUID campaignId, DefinitionRef definition, UUID targetId) {
    public ActiveEffect {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaignId, "campaignId");
        Objects.requireNonNull(definition, "definition");
        Objects.requireNonNull(targetId, "targetId");
    }
}
