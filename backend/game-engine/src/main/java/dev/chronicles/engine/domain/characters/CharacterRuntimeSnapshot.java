package dev.chronicles.engine.domain.characters;

import java.util.List;
import java.util.Objects;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Deliberate read/persistence snapshot of the currently supported runtime state. */
public record CharacterRuntimeSnapshot(PlayerCharacter character, List<ResourcePoolSnapshot> resources) {
    public CharacterRuntimeSnapshot {
        Objects.requireNonNull(character,"character");
        resources = List.copyOf(resources);
        Set<UUID> ids = new HashSet<>();
        for (ResourcePoolSnapshot pool : resources) {
            if (!ids.add(pool.ref().id())) throw new IllegalArgumentException("Duplicate resource identity");
        }
    }
}
