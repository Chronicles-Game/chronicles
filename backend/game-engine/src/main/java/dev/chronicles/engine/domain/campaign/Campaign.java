package dev.chronicles.engine.domain.campaign;

import dev.chronicles.engine.domain.characters.PlayerCharacter;
import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.Objects;
import java.util.UUID;

/** Independent campaign snapshot; related entities are referenced by campaign ID. */
public record Campaign(UUID id, String name, CampaignSettings settings, GameMode mode) {
    public Campaign {
        Objects.requireNonNull(id, "id");
        name = DomainValidation.nonBlank(name, "campaign name");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(mode, "mode");
    }

    /** Checks ownership and the configured level cap, not full rules eligibility. */
    public void validateCharacter(PlayerCharacter character) {
        Objects.requireNonNull(character, "character");
        if (!id.equals(character.campaignId())) {
            throw new IllegalArgumentException("Character belongs to a different campaign");
        }
        if (character.progression().level() > settings.maxCharacterLevel()) {
            throw new IllegalArgumentException("Character exceeds the campaign level cap");
        }
    }
}
