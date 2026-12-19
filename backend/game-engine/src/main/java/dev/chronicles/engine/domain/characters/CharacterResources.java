package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Controlled counters. Definition eligibility, effects and recovery timing are
 * decided by authorized rule services, not by the counter itself. */
public final class CharacterResources {
    private static final class Pool {
        private final int capacity;
        private int available;
        private Pool(ResourcePoolSnapshot snapshot) {
            capacity = snapshot.capacity();
            available = snapshot.available();
        }
    }
    private final Map<DefinitionRef, Pool> pools = new LinkedHashMap<>();

    public CharacterResources(List<ResourcePoolSnapshot> initial) {
        for (ResourcePoolSnapshot snapshot : List.copyOf(initial)) add(snapshot);
    }

    public void add(ResourcePoolSnapshot snapshot) {
        Objects.requireNonNull(snapshot,"snapshot");
        if (pools.keySet().stream().anyMatch(ref -> ref.id().equals(snapshot.ref().id()))) {
            throw new IllegalArgumentException("Duplicate resource identity");
        }
        pools.put(snapshot.ref(),new Pool(snapshot));
    }

    public int available(DefinitionRef ref) { return requirePool(ref).available; }

    public void spend(DefinitionRef ref, int amount) {
        Pool pool = requirePool(ref);
        if (amount < 0 || amount > pool.available) throw new IllegalArgumentException("Invalid or insufficient resource");
        pool.available -= amount;
    }

    public void recover(DefinitionRef ref, int amount) {
        Pool pool = requirePool(ref);
        if (amount < 0) throw new IllegalArgumentException("Negative recovery");
        pool.available += Math.min(amount,pool.capacity - pool.available);
    }

    public List<ResourcePoolSnapshot> snapshot() {
        return pools.entrySet().stream()
                .map(e -> new ResourcePoolSnapshot(e.getKey(),e.getValue().capacity,e.getValue().available)).toList();
    }

    private Pool requirePool(DefinitionRef ref) {
        Pool pool = pools.get(Objects.requireNonNull(ref,"ref"));
        if (pool == null) throw new IllegalArgumentException("Unknown resource revision");
        return pool;
    }
}
