package dev.chronicles.engine.domain.characters.modifiers;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Identity of one active application/grant on one entity; not a player-supplied DTO. */
public record ModifierSource(UUID campaignId, UUID targetId, UUID applicationId,
                             Kind kind, DefinitionRef definition) {
    public enum Kind { SPELL, FEAT, EQUIPMENT, CLASS_FEATURE, SPECIES, BACKGROUND, ACTIVE_EFFECT, CIRCUMSTANCE, HOMEBREW }
    public ModifierSource {
        Objects.requireNonNull(campaignId, "campaignId");
        Objects.requireNonNull(targetId, "targetId");
        Objects.requireNonNull(applicationId, "applicationId");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(definition, "definition");
    }
}
