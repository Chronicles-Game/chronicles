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

    void requireManagedCapacities(Map<DefinitionRef,Integer> expected) {
        expected.forEach((ref,capacity) -> {
            if (requirePool(ref).capacity != capacity) {
                throw new IllegalArgumentException("Saved managed resource capacity differs from rules");
            }
        });
    }

    /** Prepare a replacement, without mutating existing pools. Each previously spent
     * unit remains spent. The numerical-only path intentionally disallows reductions;
     * retiring/replacing balances requires a feature-specific policy.
     */
    CharacterResources expanded(Map<DefinitionRef,Integer> previous,Map<DefinitionRef,Integer> next) {
        requireManagedCapacities(previous);
        for (var entry : previous.entrySet()) {
            if (!next.containsKey(entry.getKey()) || next.get(entry.getKey()) < entry.getValue()) {
                throw new IllegalArgumentException("Resource reduction needs a resolved advancement policy");
            }
        }
        List<ResourcePoolSnapshot> updated = new ArrayList<>();
        for (ResourcePoolSnapshot pool : snapshot()) {
            if (!previous.containsKey(pool.ref())) {
                updated.add(pool);
            } else {
                int capacity = next.get(pool.ref());
                int spent = pool.capacity()-pool.available();
                updated.add(new ResourcePoolSnapshot(pool.ref(),capacity,capacity-spent));
            }
        }
        next.forEach((ref,capacity) -> {
            if (!previous.containsKey(ref)) updated.add(new ResourcePoolSnapshot(ref,capacity,capacity));
        });
        // Also detects a collision with an unrelated existing resource before commit.
        return new CharacterResources(updated);
    }

    private Pool requirePool(DefinitionRef ref) {
        Pool pool = pools.get(Objects.requireNonNull(ref,"ref"));
        if (pool == null) throw new IllegalArgumentException("Unknown resource revision");
        return pool;
    }
}
