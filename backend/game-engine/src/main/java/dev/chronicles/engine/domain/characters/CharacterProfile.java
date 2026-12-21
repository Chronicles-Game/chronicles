package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.characters.naming.NameValidator;
import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.*;

/**
 * Immutable narrative/appearance data. No field grants game rules, ability
 * modifiers, background features, equipment or other mechanical benefits.
 * Text is user content, not instructions to the engine or to the AI.
 */
public record CharacterProfile(String givenName, Optional<String> familyName,
                               OptionalInt age, Optional<String> appearance,
                               Optional<String> backstory, Optional<String> personalityTraits,
                               Optional<String> ideals, Optional<String> bonds,
                               Optional<String> flaws, Optional<UUID> portraitMediaId,
                               Map<String, String> additionalDetails) {
    public CharacterProfile {
        givenName = NameValidator.normalize(givenName);
        familyName = Objects.requireNonNull(familyName, "familyName")
                .map(String::strip).filter(s -> !s.isEmpty()).map(NameValidator::normalize);
        Objects.requireNonNull(age, "age");
        if (age.isPresent() && age.getAsInt() < 0) {
            throw new IllegalArgumentException("Age cannot be negative");
        }
        appearance = optionalText(appearance, "appearance");
        backstory = optionalText(backstory, "backstory");
        personalityTraits = optionalText(personalityTraits, "personalityTraits");
        ideals = optionalText(ideals, "ideals");
        bonds = optionalText(bonds, "bonds");
        flaws = optionalText(flaws, "flaws");
        Objects.requireNonNull(portraitMediaId, "portraitMediaId");

        Map<String, String> normalized = new LinkedHashMap<>();
        Objects.requireNonNull(additionalDetails, "additionalDetails").forEach((key, value) -> {
            String label = NameValidator.normalize(key);
            String content = narrativeText(value, "additional detail");
            if (normalized.putIfAbsent(label, content) != null) {
                throw new IllegalArgumentException("Duplicate additional detail: " + label);
            }
        });
        additionalDetails = Collections.unmodifiableMap(normalized);
    }

    /** Preserve an existing display name verbatim (no unreliable surname inference). */
    public static CharacterProfile fromDisplayName(String name) {
        return new CharacterProfile(name, Optional.empty(), OptionalInt.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Map.of());
    }

    public String displayName() {
        return familyName.map(family -> givenName + " " + family).orElse(givenName);
    }

    private static Optional<String> optionalText(Optional<String> value, String field) {
        return Objects.requireNonNull(value, field).map(String::strip).filter(s -> !s.isEmpty())
                .map(s -> narrativeText(s, field));
    }

    private static String narrativeText(String value, String field) {
        String text = DomainValidation.nonBlank(value, field);
        // Preserve paragraphs and tabs, but reject other non-printing controls.
        if (text.codePoints().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t')) {
            throw new IllegalArgumentException(field + " contains a control character");
        }
        return text;
    }
}
