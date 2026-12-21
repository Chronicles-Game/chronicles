package dev.chronicles.engine.domain.characters.naming;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.characters.CharacterCatalog;
import dev.chronicles.engine.domain.characters.CharacterDefinition.SpeciesDefinition;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Immutable name catalog bound to the server-resolved character catalog.
 * Additional profiles and recommendations are trusted cosmetic data, not player payloads.
 */
public final class NameProfileCatalog {
    private static final String RESOURCE = "profiles.properties";
    private final CharacterCatalog characters;
    private final Map<String, NameProfile> profiles;
    private final Map<DefinitionRef, String> recommendations;

    private NameProfileCatalog(CharacterCatalog characters, Map<String, NameProfile> profiles,
                               Map<DefinitionRef, String> recommendations) {
        this.characters = characters;
        this.profiles = Collections.unmodifiableMap(new LinkedHashMap<>(profiles));
        this.recommendations = Map.copyOf(recommendations);
    }

    public static NameProfileCatalog resolve(Campaign campaign, CharacterCatalog characters) {
        return resolve(campaign, characters, List.of(), Map.of());
    }

    public static NameProfileCatalog resolve(Campaign campaign, CharacterCatalog characters,
            Collection<NameProfile> additionalProfiles, Map<DefinitionRef, String> additionalRecommendations) {
        Objects.requireNonNull(characters, "characters").validateScope(campaign);
        Properties data = load();
        Map<String, NameProfile> profiles = new LinkedHashMap<>();
        Map<DefinitionRef, String> builtInRecommendations = new HashMap<>();
        for (String id : list(data, "profiles")) {
            String prefix = id + ".";
            Map<NameTemplate, Integer> weights = new EnumMap<>(NameTemplate.class);
            for (String entry : list(data, prefix + "weights")) {
                String[] pair = entry.split(":", -1);
                if (pair.length != 2 || weights.putIfAbsent(NameTemplate.valueOf(pair[0]),
                        Integer.parseInt(pair[1])) != null) {
                    throw new IllegalArgumentException("Invalid or duplicate template weight: " + entry);
                }
            }
            NameProfile profile = new NameProfile(id, required(data, prefix + "display"),
                    list(data, prefix + "ready"), list(data, prefix + "prefixes"),
                    list(data, prefix + "middles"), list(data, prefix + "suffixes"), weights);
            addProfile(profiles, profile);
            DefinitionRef species = new DefinitionRef(UUID.fromString(required(data, prefix + "species")),
                    Integer.parseInt(required(data, prefix + "revision")));
            if (builtInRecommendations.putIfAbsent(species, id) != null) {
                throw new IllegalArgumentException("Duplicate built-in species recommendation");
            }
        }
        Set<String> reservedIds = Set.copyOf(profiles.keySet());

        Map<DefinitionRef, String> recommendations = new HashMap<>();
        for (SpeciesDefinition species : characters.definitions(SpeciesDefinition.class)) {
            String id = builtInRecommendations.get(species.ref());
            if (id != null) recommendations.put(species.ref(), id);
            else if (characters.sourceOf(species.ref()) != CharacterCatalog.Source.CAMPAIGN_CUSTOM) {
                throw new IllegalStateException("Missing official species name profile: " + species.ref());
            }
        }
        profiles.keySet().retainAll(new HashSet<>(recommendations.values()));
        for (NameProfile profile : additionalProfiles) {
            if (reservedIds.contains(profile.id())) throw new IllegalArgumentException("Reserved name profile id: " + profile.id());
            addProfile(profiles, profile);
        }
        for (var entry : additionalRecommendations.entrySet()) {
            characters.require(entry.getKey(), SpeciesDefinition.class);
            if (!profiles.containsKey(entry.getValue())) throw new IllegalArgumentException("Unknown profile recommendation");
            recommendations.put(entry.getKey(), entry.getValue());
        }
        return new NameProfileCatalog(characters, profiles, recommendations);
    }

    public List<NameProfile> profiles() { return List.copyOf(profiles.values()); }

    public NameProfile require(String id) {
        NameProfile profile = profiles.get(id);
        if (profile == null) throw new IllegalArgumentException("Unknown name profile: " + id);
        return profile;
    }

    public Optional<NameProfile> recommendation(DefinitionRef species) {
        characters.require(species, SpeciesDefinition.class);
        return Optional.ofNullable(recommendations.get(species)).map(this::require);
    }

    public NameProfile select(NameGenerationRequest request) {
        Objects.requireNonNull(request, "request");
        Optional<NameProfile> recommended = request.species().flatMap(this::recommendation);
        return request.profileId().map(this::require).orElseGet(() -> recommended.orElseThrow(
                () -> new IllegalArgumentException("No default name profile; select one explicitly")));
    }

    private static void addProfile(Map<String, NameProfile> profiles, NameProfile profile) {
        if (profiles.putIfAbsent(profile.id(), profile) != null) {
            throw new IllegalArgumentException("Duplicate name profile: " + profile.id());
        }
    }

    private static Properties load() {
        try (InputStream input = NameProfileCatalog.class.getResourceAsStream(RESOURCE)) {
            if (input == null) throw new IllegalStateException("Name profile resource missing");
            Properties data = new Properties();
            data.load(new InputStreamReader(input, StandardCharsets.UTF_8));
            return data;
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read name profiles", exception);
        }
    }

    private static String required(Properties data, String key) {
        String value = data.getProperty(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing name profile field: " + key);
        return value.strip();
    }

    private static List<String> list(Properties data, String key) {
        String value = required(data, key);
        return Arrays.stream(value.split(",", -1)).map(String::strip).toList();
    }
}
