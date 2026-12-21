package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.rules.RuleSetRef;
import java.util.*;

/**
 * Resolved content from an authorized, version-pinned campaign catalog.
 * This is a trusted server-to-engine input, NOT proof of approval or a request DTO.
 * Server must enforce who approves content and pin this exact immutable definition set
 * to the campaign rules version. Clients and AI must never construct authoritative inputs.
 */
public record ApprovedCharacterContent(UUID campaignId, RuleSetRef rules, List<CharacterDefinition> definitions) {
    public ApprovedCharacterContent {
        Objects.requireNonNull(campaignId,"campaignId");
        Objects.requireNonNull(rules,"rules");
        definitions = List.copyOf(definitions);
    }
}
