package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.ClassDefinition;
import dev.chronicles.engine.domain.characters.naming.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;

public final class CharacterProfileChecks {
    private static PlayerCharacter base(Campaign c, String name) {
        return new PlayerCharacter(UUID.randomUUID(), c.id(), name,
                new AbilityScores(14, 14, 14, 14, 14, 14),
                new HitPoints(12, 6, 2), new CharacterProgression(1, 900),
                new Inventory(c.id(), List.of()));
    }

    private static CharacterProfile detailed(String given, Optional<String> family,
                                               OptionalInt age, Optional<UUID> media,
                                               Map<String, String> extras) {
        return new CharacterProfile(given, family, age,
                Optional.of("Silver cloak"), Optional.of("A traveller.\nSearching for a lost friend."),
                Optional.of("Curious"), Optional.of("Freedom"), Optional.of("My family"),
                Optional.of("Impatience"), media, extras);
    }

    public static void legacyNameAndConstructorsRemainCompatible() {
        var campaign = campaign(RuleMode.STRICT_DND);
        var original = base(campaign, "Элариан де Морвейн");
        var old = new CharacterRuntimeSnapshot(original, List.of());
        equal(original.name(), old.profile().givenName());
        equal(Optional.empty(), old.profile().familyName());
        equal(OptionalInt.empty(), old.profile().age());
        equal(Optional.empty(), old.profile().portraitMediaId());
        equal(Map.of(), old.profile().additionalDetails());
        equal(old, new CharacterRuntimeSnapshot(original, List.of(), Optional.empty()));
        equal(old, new CharacterRuntimeSnapshot(original, List.of(), Optional.empty(), List.of()));
        equal(old, new CharacterRuntimeSnapshot(original, List.of(), Optional.empty(), List.of(), ProficiencyState.empty()));
        var restored = CharacterState.restore(campaign, original, Optional.empty());
        equal(original, restored.snapshot());
        equal(old, restored.runtimeSnapshot());
    }

    public static void allFieldsSurviveSaveRestoreInBothModes() {
        for (var mode : RuleMode.values()) {
            var campaign = campaign(mode);
            var profile = detailed("Элариан", Optional.of("Морвейн"), OptionalInt.of(236),
                    Optional.of(UUID.randomUUID()), Map.of("favorite instrument", "Lute", "height", "190 cm"));
            var base = base(campaign, profile.displayName());
            var res = new ResourcePoolSnapshot(ref(), 4, 2);
            var saved = new CharacterRuntimeSnapshot(base, List.of(res), Optional.empty(), List.of(),
                    ProficiencyState.empty(), profile);
            var restored = CharacterState.restore(campaign, saved, Optional.empty());
            equal(profile, restored.profile());
            equal(saved, restored.runtimeSnapshot());
            equal(profile.displayName(), restored.snapshot().name());
            equal(2, restored.resourceAvailable(res.ref()));
            equal(Optional.of("A traveller.\nSearching for a lost friend."), restored.profile().backstory());
        }
    }

    public static void updatePreservesIdentityAndMechanicalState() {
        var c = campaign(RuleMode.STRICT_DND);
        var state = CharacterState.restore(c, base(c, "Original"), Optional.empty());
        var res = new ResourcePoolSnapshot(ref(), 5, 3);
        state.addResource(res);
        var before = state.runtimeSnapshot();
        var updated = detailed("Mira", Optional.of("Valen"), OptionalInt.of(27), Optional.of(UUID.randomUUID()),
                Map.of("Class", "Queen", "strength", "999"));
        state.updateProfile(updated);
        var after = state.runtimeSnapshot();
        equal("Mira Valen", after.character().name());
        equal(updated, after.profile());
        equal(before.character().id(), after.character().id());
        equal(before.character().campaignId(), after.character().campaignId());
        equal(before.character().abilities(), after.character().abilities());
        equal(before.character().hitPoints(), after.character().hitPoints());
        equal(before.character().progression(), after.character().progression());
        equal(before.character().inventory(), after.character().inventory());
        equal(before.resources(), after.resources());
        equal(before.classLevels(), after.classLevels());
        equal(before.featureAcquisitions(), after.featureAcquisitions());
        equal(before.proficiencies(), after.proficiencies());
        equal("Original", before.profile().displayName());
        try {
            state.updateProfile(null);
            throw new AssertionError("Expected null rejection");
        } catch (NullPointerException expected) { }
        equal(after, state.runtimeSnapshot());
        state.updateProfile(CharacterProfile.fromDisplayName("Mira"));
        equal("Mira", state.snapshot().name());
        equal(Optional.empty(), state.profile().portraitMediaId());
        equal(Map.of(), state.profile().additionalDetails());
    }

    public static void profileSurvivesAllocatedLevelUpAndRestore() {
        var c = campaign(RuleMode.STRICT_DND);
        var cat = baseline(c);
        var fighter = named(cat, ClassDefinition.class, "Fighter");
        var levels = new ClassLevels(List.of(new ClassLevels.Entry(fighter.ref(), 1, Optional.empty())));
        var profile = detailed("Dorvak", Optional.of("Stone"), OptionalInt.of(80), Optional.empty(), Map.of());
        var original = base(c, profile.displayName());
        var pools = CharacterCapacity.managedResources(c, cat, levels, original.abilities()).entrySet().stream()
                .map(e -> new ResourcePoolSnapshot(e.getKey(), e.getValue(), e.getValue())).toList();
        var saved = new CharacterRuntimeSnapshot(original, pools, Optional.of(levels), List.of(),
                ProficiencyState.empty(), profile);
        var state = CharacterState.restore(c, saved, Optional.empty(), cat);
        equal(saved, state.runtimeSnapshot());
        state.advance(1, fighter.ref(), Optional.empty(), Map.of());
        equal(2, state.level());
        equal(profile, state.profile());
        equal(profile.displayName(), state.snapshot().name());
        var after = state.runtimeSnapshot();
        equal(after, CharacterState.restore(c, after, Optional.empty(), cat).runtimeSnapshot());
    }

    public static void nameGeneratorCanSupplyInitialProfileName() {
        var c = campaign(RuleMode.STRICT_DND);
        var cat = baseline(c);
        var generated = new NameGenerator(NameProfileCatalog.resolve(c, cat), new Random(10))
                .generate(new NameGenerationRequest(Optional.empty(), Optional.of("elf")));
        var profile = CharacterProfile.fromDisplayName(generated.name());
        equal(generated.name(), profile.displayName());
        equal(Optional.empty(), profile.familyName());
    }

    public static void invalidProfileDataAndSnapshotMismatchAreRejected() {
        reject(() -> CharacterProfile.fromDisplayName(" "));
        reject(() -> CharacterProfile.fromDisplayName("A\nB"));
        reject(() -> detailed("A", Optional.of("B\tC"), OptionalInt.empty(), Optional.empty(), Map.of()));
        reject(() -> detailed("A", Optional.empty(), OptionalInt.of(-1), Optional.empty(), Map.of()));
        reject(() -> detailed("A", Optional.empty(), OptionalInt.empty(), Optional.empty(), Map.of(" ", "value")));
        reject(() -> detailed("A", Optional.empty(), OptionalInt.empty(), Optional.empty(), Map.of("key", " ")));
        reject(() -> detailed("A", Optional.empty(), OptionalInt.empty(), Optional.empty(), Map.of("key", "A\u0000B")));
        reject(() -> detailed("A", Optional.empty(), OptionalInt.empty(), Optional.empty(), Map.of("key", "1", " key ", "2")));
        var c = campaign(RuleMode.STRICT_DND);
        reject(() -> new CharacterRuntimeSnapshot(base(c, "A"), List.of(), Optional.empty(), List.of(),
                ProficiencyState.empty(), CharacterProfile.fromDisplayName("B")));
        var profile = detailed("  A  ", Optional.of("   "), OptionalInt.of(0), Optional.empty(), Map.of());
        equal("A", profile.displayName());
        equal(Optional.empty(), profile.familyName());
        equal(OptionalInt.of(0), profile.age());
    }

    public static void additionalDetailsAreImmutableAndIndependent() {
        var input = new LinkedHashMap<String, String>();
        input.put("  Hobby  ", "  Chess  ");
        var profile = detailed("A", Optional.empty(), OptionalInt.empty(), Optional.empty(), input);
        input.put("Hobby", "Other");
        equal(Map.of("Hobby", "Chess"), profile.additionalDetails());
        try {
            profile.additionalDetails().put("Extra", "value");
            throw new AssertionError("Expected immutable details");
        } catch (UnsupportedOperationException expected) { }
        var c = campaign(RuleMode.CUSTOM_DND);
        var first = CharacterState.restore(c, base(c, "A"), Optional.empty());
        var second = CharacterState.restore(c, base(c, "A"), Optional.empty());
        first.updateProfile(profile);
        equal(Map.of(), second.profile().additionalDetails());
        equal("A", second.snapshot().name());
    }
}
