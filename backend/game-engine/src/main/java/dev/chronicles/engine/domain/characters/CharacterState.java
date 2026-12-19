package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.Objects;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Stable, controlled mutable runtime character. PlayerCharacter remains the immutable
 * snapshot for deliberate persistence/read projection. No snapshots are retained here.
 * The application must serialize authorized operations and coordinate transactions.
 * Never deserialize player/AI requests into this class or its trusted restore input.
 */
public final class CharacterState {
    private final UUID id;
    private final UUID campaignId;
    private final String name;
    private final AbilityScores abilities;
    private final Inventory inventory;
    private final ProgressionRules progressionRules;
    private final CharacterResources resources;
    private final int level;
    private final int maximumHp;
    private int currentHp;
    private int temporaryHp;
    private long experiencePoints;

    private CharacterState(PlayerCharacter snapshot, ProgressionRules progressionRules, List<ResourcePoolSnapshot> resourceSnapshots) {
        id = snapshot.id();
        campaignId = snapshot.campaignId();
        name = snapshot.name();
        abilities = snapshot.abilities();
        inventory = snapshot.inventory();
        this.progressionRules = progressionRules;
        resources = new CharacterResources(resourceSnapshots);
        level = snapshot.progression().level();
        experiencePoints = snapshot.progression().experiencePoints();
        maximumHp = snapshot.hitPoints().maximum();
        currentHp = snapshot.hitPoints().current();
        temporaryHp = snapshot.hitPoints().temporary();
        if (experiencePoints < progressionRules.xpForLevel(level)) {
            throw new IllegalArgumentException("Experience below current level threshold");
        }
    }

    public static CharacterState restore(Campaign campaign, PlayerCharacter snapshot,
                                         Optional<CustomProgression> customProgression) {
        return restore(campaign, new CharacterRuntimeSnapshot(snapshot, List.of()), customProgression);
    }

    public static CharacterState restore(Campaign campaign, CharacterRuntimeSnapshot snapshot,
                                         Optional<CustomProgression> customProgression) {
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(campaign, "campaign").validateCharacter(snapshot.character());
        return new CharacterState(snapshot.character(), ProgressionRules.resolve(campaign.settings(), customProgression), snapshot.resources());
    }

    public UUID id() { return id; }
    public UUID campaignId() { return campaignId; }
    public int currentHp() { return currentHp; }
    public int maximumHp() { return maximumHp; }
    public int temporaryHp() { return temporaryHp; }
    public int level() { return level; }
    public long experiencePoints() { return experiencePoints; }
    public int proficiencyBonus() { return progressionRules.proficiencyBonus(level); }

    /**
     * Apply already resolved damage after Combat/Damage rules. Does not resolve
     * death, damage typing, resistance, concentration or reactions.
     */
    public void applyResolvedDamage(int damage) {
        nonnegative(damage);
        int absorbed = Math.min(temporaryHp, damage);
        temporaryHp -= absorbed;
        currentHp = Math.max(0, currentHp - (damage - absorbed));
    }

    /** Numerical healing after eligibility (including life/death state) is checked. */
    public void heal(int amount) {
        nonnegative(amount);
        currentHp += Math.min(maximumHp - currentHp, amount);
    }

    /**
     * When temporary HP already exist, the authorized recipient chooses whether to
     * keep them or replace them with the offer. If none exist, apply the grant.
     */
    public void receiveTemporaryHp(int amount, boolean replaceExisting) {
        nonnegative(amount);
        if (temporaryHp == 0 || replaceExisting) temporaryHp = amount;
    }

    public void awardExperience(long amount) {
        if (amount < 0) throw new IllegalArgumentException("Negative experience award");
        experiencePoints = Math.addExact(experiencePoints, amount);
    }

    public boolean isNextLevelEligible() {
        return level < progressionRules.maximumLevel() && experiencePoints >= progressionRules.xpForLevel(level + 1);
    }

    /** Trusted rule services determine when a resource is granted or recovered. */
    public void addResource(ResourcePoolSnapshot initial) { resources.add(initial); }
    public int resourceAvailable(DefinitionRef ref) { return resources.available(ref); }
    public void spendResource(DefinitionRef ref, int amount) { resources.spend(ref, amount); }
    public void recoverResource(DefinitionRef ref, int amount) { resources.recover(ref, amount); }

    /** Complete currently supported runtime read/persistence snapshot. */
    public CharacterRuntimeSnapshot runtimeSnapshot() {
        return new CharacterRuntimeSnapshot(snapshot(), resources.snapshot());
    }

    /** Base CHR-03-01 projection only; use runtimeSnapshot() to persist resources too.
     * Create only at an explicit boundary; mutations do not call this. */
    public PlayerCharacter snapshot() {
        return new PlayerCharacter(id, campaignId, name, abilities, new HitPoints(maximumHp, currentHp, temporaryHp),
                new CharacterProgression(level, experiencePoints), inventory);
    }

    private static void nonnegative(int amount) {
        if (amount < 0) throw new IllegalArgumentException("Negative amount");
    }
}
