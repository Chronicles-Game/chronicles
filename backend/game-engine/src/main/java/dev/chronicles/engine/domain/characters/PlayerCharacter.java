package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DomainValidation;
import dev.chronicles.engine.domain.inventory.Inventory;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable character snapshot, not a public command DTO.
 * Identity is id; compare campaignId + id for references, not record equality.
 */
public record PlayerCharacter(UUID id, UUID campaignId, String name, AbilityScores abilities,
                              HitPoints hitPoints, CharacterProgression progression, Inventory inventory) {
    public PlayerCharacter {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaignId, "campaignId");
        name = DomainValidation.nonBlank(name, "character name");
        Objects.requireNonNull(abilities, "abilities");
        Objects.requireNonNull(hitPoints, "hitPoints");
        Objects.requireNonNull(progression, "progression");
        Objects.requireNonNull(inventory, "inventory");
        if (!campaignId.equals(inventory.campaignId())) {
            throw new IllegalArgumentException("Inventory belongs to a different campaign");
        }
    }
}
