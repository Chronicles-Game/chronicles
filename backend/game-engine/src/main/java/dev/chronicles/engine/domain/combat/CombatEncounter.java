package dev.chronicles.engine.domain.combat;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Active encounter snapshot. Initiative resolution, turns and actions are not implemented here. */
public record CombatEncounter(UUID id, UUID campaignId, List<UUID> initiativeOrder, TurnState turn) {
    public CombatEncounter {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaignId, "campaignId");
        initiativeOrder = List.copyOf(initiativeOrder);
        Objects.requireNonNull(turn, "turn");
        if (initiativeOrder.isEmpty() || new HashSet<>(initiativeOrder).size() != initiativeOrder.size()) {
            throw new IllegalArgumentException("Initiative order must be nonempty and unique");
        }
        if (turn.participantIndex() >= initiativeOrder.size()) {
            throw new IllegalArgumentException("Turn index is outside initiative order");
        }
    }

    public UUID currentParticipantId() {
        return initiativeOrder.get(turn.participantIndex());
    }
}
