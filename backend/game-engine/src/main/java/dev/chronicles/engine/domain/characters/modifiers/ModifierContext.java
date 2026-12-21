package dev.chronicles.engine.domain.characters.modifiers;

import dev.chronicles.engine.domain.campaign.Campaign;
import java.util.*;

/** Only trusted rule services resolve the campaign, affected entity and contextual facts. */
public record ModifierContext(Campaign campaign, UUID targetId, Set<String> facts) {
    public ModifierContext {
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(targetId, "targetId");
        facts = ModifierCondition.facts(facts);
    }
}
