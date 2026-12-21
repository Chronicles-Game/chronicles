package dev.chronicles.engine.domain.characters;

import java.util.List;
import java.util.Optional;
import java.util.Objects;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Deliberate read/persistence snapshot of the currently supported runtime state. */
public record CharacterRuntimeSnapshot(PlayerCharacter character, List<ResourcePoolSnapshot> resources,
                                       Optional<ClassLevels> classLevels,List<FeatureAcquisition> featureAcquisitions,
                                       ProficiencyState proficiencies, CharacterProfile profile,
                                       Optional<CharacterOrigin> origin) {
    /** Source-compatible increment 10 constructor; older snapshots lack known origin. */
    public CharacterRuntimeSnapshot(PlayerCharacter character,List<ResourcePoolSnapshot> resources,
                                    Optional<ClassLevels> classLevels,List<FeatureAcquisition> featureAcquisitions,
                                    ProficiencyState proficiencies,CharacterProfile profile) {
        this(character, resources, classLevels, featureAcquisitions, proficiencies, profile, Optional.empty());
    }
    /** Legacy source-compatible constructor; retain the full old display name. */
    public CharacterRuntimeSnapshot(PlayerCharacter character,List<ResourcePoolSnapshot> resources,
                                    Optional<ClassLevels> classLevels,List<FeatureAcquisition> featureAcquisitions,
                                    ProficiencyState proficiencies) {
        this(character, resources, classLevels, featureAcquisitions, proficiencies,
                CharacterProfile.fromDisplayName(character.name()));
    }
    public CharacterRuntimeSnapshot(PlayerCharacter character,List<ResourcePoolSnapshot> resources,
                                    Optional<ClassLevels> classLevels,List<FeatureAcquisition> featureAcquisitions) {
        this(character,resources,classLevels,featureAcquisitions,ProficiencyState.empty());
    }
    public CharacterRuntimeSnapshot(PlayerCharacter character,List<ResourcePoolSnapshot> resources) {
        this(character,resources,Optional.empty(),List.of());
    }
    public CharacterRuntimeSnapshot(PlayerCharacter character,List<ResourcePoolSnapshot> resources,Optional<ClassLevels> classLevels) {
        this(character,resources,classLevels,List.of());
    }
    public CharacterRuntimeSnapshot {
        Objects.requireNonNull(character,"character");
        Objects.requireNonNull(profile,"profile");
        if (!character.name().equals(profile.displayName())) {
            throw new IllegalArgumentException("Character name does not match saved profile");
        }
        resources = List.copyOf(resources);
        Objects.requireNonNull(classLevels,"classLevels");
        Objects.requireNonNull(origin,"origin");
        if (origin.isPresent() && classLevels.isEmpty()) {
            throw new IllegalArgumentException("Character origin requires class allocation");
        }
        featureAcquisitions = List.copyOf(featureAcquisitions);
        Objects.requireNonNull(proficiencies,"proficiencies");
        if (classLevels.isEmpty() && (!featureAcquisitions.isEmpty() || !proficiencies.grants().isEmpty())) {
            throw new IllegalArgumentException("Feature acquisitions require class allocation");
        }
        Set<FeatureAcquisition.Milestone> milestones = new HashSet<>();
        for (var acquisition : featureAcquisitions) {
            if (!milestones.add(acquisition.milestone())) throw new IllegalArgumentException("Duplicate acquired milestone");
        }
        if (classLevels.isPresent() && classLevels.get().totalLevel() != character.progression().level()) {
            throw new IllegalArgumentException("Class allocation does not match saved character level");
        }
        Set<UUID> ids = new HashSet<>();
        for (ResourcePoolSnapshot pool : resources) {
            if (!ids.add(pool.ref().id())) throw new IllegalArgumentException("Duplicate resource identity");
        }
    }
}
