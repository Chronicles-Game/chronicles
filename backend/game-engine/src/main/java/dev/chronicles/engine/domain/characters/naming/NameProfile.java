package dev.chronicles.engine.domain.characters.naming;

import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.*;

/** Immutable cosmetic content, independent of species and class definitions. */
public record NameProfile(String id, String displayName, List<String> readyNames,
                          List<String> prefixes, List<String> middles, List<String> suffixes,
                          Map<NameTemplate, Integer> weights) {
    public NameProfile {
        id = DomainValidation.nonBlank(id, "name profile id");
        if (!id.matches("[a-z][a-z0-9_-]*")) throw new IllegalArgumentException("Invalid name profile id");
        displayName = NameValidator.normalize(displayName);
        readyNames = validateParts(readyNames);
        prefixes = validateParts(prefixes);
        middles = validateParts(middles);
        suffixes = validateParts(suffixes);
        weights = Map.copyOf(weights);
        if (weights.isEmpty()) throw new IllegalArgumentException("Name profile needs a template");
        int total = 0;
        for (var entry : weights.entrySet()) {
            if (entry.getValue() <= 0) throw new IllegalArgumentException("Template weight must be positive");
            total = Math.addExact(total, entry.getValue());
            boolean available = switch (entry.getKey()) {
                case READY -> !readyNames.isEmpty();
                case PREFIX_SUFFIX -> !prefixes.isEmpty() && !suffixes.isEmpty();
                case PREFIX_MIDDLE_SUFFIX -> !prefixes.isEmpty() && !middles.isEmpty() && !suffixes.isEmpty();
            };
            if (!available) throw new IllegalArgumentException("Missing parts for template " + entry.getKey());
        }
    }

    private static List<String> validateParts(List<String> parts) {
        List<String> normalized = parts.stream().map(NameValidator::normalize).toList();
        if (new HashSet<>(normalized).size() != normalized.size()) {
            throw new IllegalArgumentException("Duplicate name part");
        }
        return normalized;
    }
}
