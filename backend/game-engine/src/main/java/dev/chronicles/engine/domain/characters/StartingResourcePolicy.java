package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import java.util.*;

/** Explicit, approved starting balances for the resource metrics of a custom
 * class or level-one subclass. Hit Dice and actual spell resources are separate.
 */
public record StartingResourcePolicy(DefinitionRef ref, String name, DefinitionRef owner,
                                     Map<String, InitialBalance> balances) implements CharacterDefinition {
    public record InitialBalance(OptionalInt amount) {
        public InitialBalance {
            Objects.requireNonNull(amount, "amount");
            if (amount.isPresent() && amount.getAsInt() < 0) {
                throw new IllegalArgumentException("Negative starting resource balance");
            }
        }
        public static InitialBalance full() { return new InitialBalance(OptionalInt.empty()); }
        public static InitialBalance fixed(int amount) { return new InitialBalance(OptionalInt.of(amount)); }
        public int resolve(int capacity) {
            if (capacity < 0 || amount.isPresent() && amount.getAsInt() > capacity) {
                throw new IllegalArgumentException("Starting resource balance exceeds capacity");
            }
            return amount.orElse(capacity);
        }
    }

    public StartingResourcePolicy {
        Objects.requireNonNull(ref, "ref");
        name = DomainValidation.nonBlank(name, "name");
        Objects.requireNonNull(owner, "owner");
        balances = Map.copyOf(balances);
        if (balances.isEmpty() || balances.keySet().stream().anyMatch(String::isBlank)) {
            throw new IllegalArgumentException("Starting resource policy must specify resource keys");
        }
    }
}
