package dev.chronicles.engine.domain.characters;

import java.util.List;
import java.util.Optional;
import java.util.Objects;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Deliberate read/persistence snapshot of the currently supported runtime state. */
public record CharacterRuntimeSnapshot(PlayerCharacter character, List<ResourcePoolSnapshot> resources,
                                       Optional<ClassLevels> classLevels) {
    public CharacterRuntimeSnapshot(PlayerCharacter character,List<ResourcePoolSnapshot> resources) {
        this(character,resources,Optional.empty());
    }
    public CharacterRuntimeSnapshot {
        Objects.requireNonNull(character,"character");
        resources = List.copyOf(resources);
        Objects.requireNonNull(classLevels,"classLevels");
        if (classLevels.isPresent() && classLevels.get().totalLevel() != character.progression().level()) {
            throw new IllegalArgumentException("Class allocation does not match saved character level");
        }
        Set<UUID> ids = new HashSet<>();
        for (ResourcePoolSnapshot pool : resources) {
            if (!ids.add(pool.ref().id())) throw new IllegalArgumentException("Duplicate resource identity");
        }
    }
}
