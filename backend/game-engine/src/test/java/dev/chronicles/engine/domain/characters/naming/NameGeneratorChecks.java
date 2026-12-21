package dev.chronicles.engine.domain.characters.naming;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.rules.*;
import java.util.*;

public final class NameGeneratorChecks {
    private static Campaign campaign(RuleMode mode) {
        return new Campaign(UUID.randomUUID(), "Names", new CampaignSettings(
                new RuleSetRef("dnd-2024", "5.2.1", mode), 20, Optional.empty()), GameMode.EXPLORATION);
    }
    private static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
    private static void reject(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException | ArithmeticException expected) { return; }
        throw new AssertionError("Expected rejection");
    }
    private static CharacterCatalog characters(Campaign campaign, CharacterCatalog.OfficialProfile profile) {
        return CharacterCatalog.resolve(campaign, profile, Optional.empty());
    }
    private static NameProfile ready(String id) {
        return new NameProfile(id, "Moon", List.of("Nairi"), List.of(), List.of(), List.of(),
                Map.of(NameTemplate.READY, 1));
    }
    private static NameGenerationRequest request(DefinitionRef species, String profile) {
        return new NameGenerationRequest(Optional.ofNullable(species), Optional.ofNullable(profile));
    }

    public static void allSupportedOfficialSpeciesGetUniqueDefaults() {
        for (RuleMode mode : RuleMode.values()) {
            Campaign c = campaign(mode);
            for (var official : CharacterCatalog.OfficialProfile.values()) {
                var characters = characters(c, official);
                var names = NameProfileCatalog.resolve(c, characters);
                var species = characters.definitions(SpeciesDefinition.class);
                equal(official == CharacterCatalog.OfficialProfile.SRD_5_2_1 ? 9 : 10, names.profiles().size());
                Set<String> ids = new HashSet<>();
                for (var definition : species) {
                    var profile = names.recommendation(definition.ref()).orElseThrow();
                    if (!ids.add(profile.id())) throw new AssertionError("Repeated default profile");
                    equal(profile.id(), new NameGenerator(names).generate(request(definition.ref(), null)).profileId());
                }
                equal(species.size(), ids.size());
            }
        }
    }

    public static void profileOverrideAndNpcGenerationAreIndependentOfSpecies() {
        var c = campaign(RuleMode.STRICT_DND);
        var characters = characters(c, CharacterCatalog.OfficialProfile.SRD_5_2_1);
        var elf = characters.definitions(SpeciesDefinition.class).stream()
                .filter(s -> s.name().equals("Elf")).findFirst().orElseThrow();
        var names = NameProfileCatalog.resolve(c, characters);
        var generator = new NameGenerator(names, new Random(44));
        equal("elf", generator.generate(request(elf.ref(), null)).profileId());
        equal("human", generator.generate(request(elf.ref(), "human")).profileId());
        equal("dwarf", generator.generate(request(null, "dwarf")).profileId());
        reject(() -> generator.generate(request(elf.ref(), "aasimar")));
        reject(() -> generator.generate(request(elf.ref(), "absent")));
        reject(() -> generator.generate(request(new DefinitionRef(elf.ref().id(), 2), "human")));
        reject(() -> generator.generate(request(new DefinitionRef(UUID.randomUUID(), 1), "human")));
        reject(() -> request(null, null));
        reject(() -> NameProfileCatalog.resolve(campaign(RuleMode.STRICT_DND), characters));
    }

    public static void generationIsSeededAndVaried() {
        var c = campaign(RuleMode.STRICT_DND);
        var names = NameProfileCatalog.resolve(c, characters(c, CharacterCatalog.OfficialProfile.PHB_2024));
        for (var profile : names.profiles()) {
            var a = new NameGenerator(names, new Random(918));
            var b = new NameGenerator(names, new Random(918));
            Set<String> distinct = new HashSet<>();
            for (int i = 0; i < 200; i++) {
                var result = a.generate(request(null, profile.id()));
                equal(result, b.generate(request(null, profile.id())));
                equal(result.name(), NameValidator.normalize(result.name()));
                distinct.add(result.name());
            }
            if (distinct.size() < 30) throw new AssertionError("Insufficient variety: " + profile.id());
        }
    }

    public static void customSpeciesCanLinkOrSelectAnyProfile() {
        var c = campaign(RuleMode.CUSTOM_DND);
        var species = new SpeciesDefinition(new DefinitionRef(UUID.randomUUID(),1), "Moonfolk",
                Set.of(Size.MEDIUM),30,Set.of());
        var characters = CharacterCatalog.resolve(c, Optional.of(new ApprovedCharacterContent(
                c.id(), c.settings().rules(), List.of(species))));
        var noDefault = NameProfileCatalog.resolve(c, characters);
        equal(Optional.empty(), noDefault.recommendation(species.ref()));
        reject(() -> new NameGenerator(noDefault).generate(request(species.ref(), null)));
        equal("elf", new NameGenerator(noDefault).generate(request(species.ref(), "elf")).profileId());
        var names = NameProfileCatalog.resolve(c, characters, List.of(ready("moonfolk")),
                Map.of(species.ref(), "moonfolk"));
        equal(new NameGenerationResult("moonfolk", "Nairi"),
                new NameGenerator(names).generate(request(species.ref(), null)));
        var shared = NameProfileCatalog.resolve(c, characters, List.of(), Map.of(species.ref(), "elf"));
        equal("elf", shared.recommendation(species.ref()).orElseThrow().id());
        reject(() -> NameProfileCatalog.resolve(c, characters, List.of(ready("elf")), Map.of()));
        reject(() -> NameProfileCatalog.resolve(c, characters, List.of(ready("aasimar")), Map.of()));
        reject(() -> NameProfileCatalog.resolve(c, characters, List.of(), Map.of(species.ref(), "unknown")));
        reject(() -> NameProfileCatalog.resolve(c, characters, List.of(), Map.of(
                new DefinitionRef(species.ref().id(), 2), "elf")));
    }

    public static void cosmeticCustomProfilesAllowedInStrictMode() {
        var c = campaign(RuleMode.STRICT_DND);
        var characters = characters(c, CharacterCatalog.OfficialProfile.SRD_5_2_1);
        var names = NameProfileCatalog.resolve(c, characters, List.of(ready("moon")), Map.of());
        equal("Nairi", new NameGenerator(names).generate(request(null, "moon")).name());
    }

    public static void malformedProfilesAreRejectedAndCollectionsAreImmutable() {
        reject(() -> new NameProfile("bad", "Bad", List.of(), List.of(), List.of(), List.of(),
                Map.of(NameTemplate.PREFIX_SUFFIX, 1)));
        reject(() -> new NameProfile("bad", "Bad", List.of("Name"), List.of(), List.of(), List.of(),
                Map.of(NameTemplate.READY, 0)));
        reject(() -> new NameProfile("bad", "Bad", List.of("A","A"), List.of(), List.of(), List.of(),
                Map.of(NameTemplate.READY, 1)));
        reject(() -> new NameProfile("bad id", "Bad", List.of("A"), List.of(), List.of(), List.of(),
                Map.of(NameTemplate.READY, 1)));
        reject(() -> NameValidator.normalize("A\nB"));
        reject(() -> NameValidator.normalize(" "));
        equal("Элариан Морвейн", NameValidator.normalize("  Элариан Морвейн  "));
        var input = new ArrayList<>(List.of("A"));
        var profile = new NameProfile("test", "Test", input, List.of(), List.of(), List.of(),
                Map.of(NameTemplate.READY, 1));
        input.add("B");
        equal(List.of("A"), profile.readyNames());
    }
}
