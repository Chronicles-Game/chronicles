package dev.chronicles.engine.domain.world;

import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.Objects;
import java.util.UUID;

/** A named world location belonging to a campaign. */
public record Location(UUID id, UUID campaignId, String name) {
    public Location {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaignId, "campaignId");
        name = DomainValidation.nonBlank(name, "location name");
    }
}
