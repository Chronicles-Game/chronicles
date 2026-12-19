package dev.chronicles.engine.domain.inventory;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Immutable inventory snapshot. Ownership transfers are validated by later services. */
public record Inventory(UUID campaignId, List<ItemInstance> items) {
    public Inventory {
        Objects.requireNonNull(campaignId, "campaignId");
        items = List.copyOf(items);
        Set<UUID> uniqueIds = new HashSet<>();
        for (ItemInstance item : items) {
            if (!campaignId.equals(item.campaignId())) {
                throw new IllegalArgumentException("Item belongs to a different campaign");
            }
            if (!uniqueIds.add(item.id())) {
                throw new IllegalArgumentException("Duplicate item instance ID");
            }
        }
    }
}
