package dev.chronicles.engine.domain.characters.naming;

import java.util.*;
import java.util.random.RandomGenerator;

/** Pure preview service. Its random source is independent of gameplay dice. */
public final class NameGenerator {
    private final NameProfileCatalog catalog;
    private final RandomGenerator random;

    public NameGenerator(NameProfileCatalog catalog) {
        this(catalog, new Random());
    }

    /** Inject a separate random source for deterministic tests. */
    public NameGenerator(NameProfileCatalog catalog, RandomGenerator random) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.random = Objects.requireNonNull(random, "random");
    }

    public NameGenerationResult generate(NameGenerationRequest request) {
        NameProfile profile = catalog.select(request);
        int total = profile.weights().values().stream().mapToInt(Integer::intValue).sum();
        int draw = random.nextInt(total);
        // Enum order ensures reproducible selection independent of map iteration order.
        for (NameTemplate template : NameTemplate.values()) {
            draw -= profile.weights().getOrDefault(template, 0);
            if (draw < 0) {
                String name = switch (template) {
                    case READY -> pick(profile.readyNames());
                    case PREFIX_SUFFIX -> pick(profile.prefixes()) + pick(profile.suffixes());
                    case PREFIX_MIDDLE_SUFFIX -> pick(profile.prefixes()) + pick(profile.middles()) + pick(profile.suffixes());
                };
                return new NameGenerationResult(profile.id(), name);
            }
        }
        throw new IllegalStateException("Invalid template weights");
    }

    private String pick(List<String> parts) { return parts.get(random.nextInt(parts.size())); }
}
