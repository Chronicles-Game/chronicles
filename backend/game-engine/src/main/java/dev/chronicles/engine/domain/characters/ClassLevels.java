package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.characters.CharacterDefinition.ClassDefinition;
import java.util.*;

/** Class allocation for a character, ordered by first entry into each class.
 * This is class-level data, not a second mutable character or level history.
 * Validate against the pinned catalog before using a trusted saved allocation. */
public record ClassLevels(List<Entry> entries) {
    public record Entry(DefinitionRef characterClass,int level,Optional<DefinitionRef> subclass) {
        public Entry {
            Objects.requireNonNull(characterClass,"characterClass");
            Objects.requireNonNull(subclass,"subclass");
            if (level < 1) throw new IllegalArgumentException("Class level must be positive");
        }
    }

    public ClassLevels {
        entries = List.copyOf(entries);
        if (entries.isEmpty()) throw new IllegalArgumentException("At least one class required");
        Set<UUID> ids = new HashSet<>();
        int total = 0;
        for (Entry entry : entries) {
            if (!ids.add(entry.characterClass().id())) throw new IllegalArgumentException("Duplicate class identity");
            total = Math.addExact(total,entry.level());
        }
    }

    public static ClassLevels start(CharacterCatalog catalog,DefinitionRef firstClass,Optional<DefinitionRef> subclass) {
        ClassLevels allocation = new ClassLevels(List.of(new Entry(firstClass,1,subclass)));
        allocation.validate(catalog,1);
        return allocation;
    }

    public int totalLevel() {
        return entries.stream().mapToInt(Entry::level).sum();
    }

    public void validate(CharacterCatalog catalog,int expectedTotalLevel) {
        if (totalLevel() != expectedTotalLevel) throw new IllegalArgumentException("Class levels do not match character level");
        for (Entry entry : entries) {
            ClassDefinition definition = catalog.require(entry.characterClass(),ClassDefinition.class);
            if (entry.level() > definition.maximumClassLevel()) throw new IllegalArgumentException("Class level cap exceeded");
            boolean requiresSubclass = definition.subclassLevel() > 0 && entry.level() >= definition.subclassLevel();
            if (requiresSubclass != entry.subclass().isPresent()) throw new IllegalArgumentException("Missing or premature subclass");
            entry.subclass().ifPresent(ref -> catalog.validateSubclass(definition.ref(),entry.level(),ref));
        }
    }
}
