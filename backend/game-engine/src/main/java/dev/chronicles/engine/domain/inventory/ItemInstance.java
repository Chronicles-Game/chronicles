package dev.chronicles.engine.domain.inventory;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.Objects;
import java.util.UUID;

/** One identifiable item or stack of identical items in a campaign. */
public record ItemInstance(UUID id, UUID campaignId, DefinitionRef definition, int quantity) {
    public ItemInstance {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaignId, "campaignId");
        Objects.requireNonNull(definition, "definition");
        if (quantity < 1) throw new IllegalArgumentException("Item quantity must be positive");
    }
}
