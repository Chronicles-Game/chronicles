package dev.chronicles.engine.domain.characters.naming;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Caller chooses an available species, an explicit cosmetic profile, or both. */
public record NameGenerationRequest(Optional<DefinitionRef> species, Optional<String> profileId) {
    public NameGenerationRequest {
        Objects.requireNonNull(species, "species");
        Objects.requireNonNull(profileId, "profileId");
        if (species.isEmpty() && profileId.isEmpty()) {
            throw new IllegalArgumentException("Select a species or name profile");
        }
    }
}
