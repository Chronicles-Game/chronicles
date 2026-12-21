package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.inventory.Inventory;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.Objects;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Map;
import dev.chronicles.engine.domain.characters.CharacterDefinition.ClassDefinition;
import dev.chronicles.engine.domain.characters.ClassNumericProgression.Row;
import dev.chronicles.engine.domain.characters.ClassNumericProgression.Casting;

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
    private CharacterResources resources;
    private int level;
    private int maximumHp;
    private Optional<ClassLevels> classLevels = Optional.empty();
    private Campaign campaign;
    private CharacterCatalog catalog;
    private Optional<CustomProgression> customProgression = Optional.empty();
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
        if (snapshot.classLevels().isPresent()) throw new IllegalArgumentException("Class allocation requires a pinned catalog");
        return new CharacterState(snapshot.character(), ProgressionRules.resolve(campaign.settings(), customProgression), snapshot.resources());
    }

    /** Restore allocated runtime state using the trusted campaign catalog and explicit saved balances. */
    public static CharacterState restore(Campaign campaign,CharacterRuntimeSnapshot snapshot,
                                         Optional<CustomProgression> customProgression,CharacterCatalog catalog) {
        Objects.requireNonNull(snapshot,"snapshot");
        Objects.requireNonNull(catalog,"catalog").validateScope(campaign);
        campaign.validateCharacter(snapshot.character());
        ClassLevels levels = snapshot.classLevels().orElseThrow(() -> new IllegalArgumentException("Missing class allocation"));
        levels.validate(catalog,snapshot.character().progression().level());
        CharacterState state = new CharacterState(snapshot.character(),
                ProgressionRules.resolve(campaign.settings(),customProgression),snapshot.resources());
        state.resources.requireManagedCapacities(CharacterCapacity.managedResources(campaign,catalog,levels,state.abilities));
        state.classLevels = Optional.of(levels);
        state.campaign = campaign;
        state.catalog = catalog;
        state.customProgression = customProgression;
        return state;
    }

    public Optional<ClassLevels> classLevels() { return classLevels; }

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

    /**
     * Restricted atomic numerical level-up for explicitly approved custom rows.
     * Does not resolve spells, feats, proficiencies, new classes or subclass grants.
     * Those choices must be handled by a complete advancement service, not skipped.
     * Caller must serialize commands; expectedLevel prevents replay of the same step.
     */
    public void advanceNumeric(int expectedLevel,DefinitionRef targetClass) {
        if (expectedLevel != level) throw new IllegalArgumentException("Stale level-up request");
        ClassLevels current = classLevels.orElseThrow(() -> new IllegalArgumentException("Missing trusted class allocation"));
        var plan = ClassAdvancement.plan(campaign,catalog,snapshot(),current,targetClass,Optional.empty(),customProgression);
        ClassLevels.Entry old = current.entries().stream().filter(e -> e.characterClass().equals(targetClass))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("New class grants require full advancement resolution"));
        ClassDefinition definition = catalog.require(targetClass,ClassDefinition.class);
        if (catalog.sourceOf(targetClass) != CharacterCatalog.Source.CAMPAIGN_CUSTOM
                || definition.subclassLevel() != 0 || !plan.declaredFeatureRefs().isEmpty()) {
            throw new IllegalArgumentException("Class or feature grants require full advancement resolution");
        }
        var table = definition.numericProgression().orElseThrow(() -> new IllegalArgumentException("Missing numeric progression"));
        Row previous = table.at(old.level());
        Row next = table.at(old.level()+1);
        if (!next.numericOnlyAdvancement() || !sameSpellChoices(previous.casting(),next.casting())
                || !sameNonResourceMetrics(previous,next)) {
            throw new IllegalArgumentException("Unresolved ability, spell or feature advancement");
        }
        // All checks and potentially throwing operations precede state mutation.
        int nextMaximumHp = Math.addExact(maximumHp,plan.fixedBaseHpIncrease());
        // Preserve the HP fraction, rounded half up. Long arithmetic avoids
        // overflow and floating-point rounding error for int-sized HP.
        int nextCurrentHp = Math.toIntExact(((long) currentHp * nextMaximumHp + maximumHp / 2L) / maximumHp);
        int nextLevel = plan.nextLevels().totalLevel();
        Map<DefinitionRef,Integer> previousCapacities = CharacterCapacity.managedResources(campaign,catalog,current,abilities);
        Map<DefinitionRef,Integer> nextCapacities = CharacterCapacity.managedResources(campaign,catalog,plan.nextLevels(),abilities);
        CharacterResources nextResources = resources.expanded(previousCapacities,nextCapacities);
        Optional<ClassLevels> nextAllocation = Optional.of(plan.nextLevels());

        // Proportional HP adjustment only; no revival, temporary HP changes, XP consumption or history.
        resources = nextResources;
        maximumHp = nextMaximumHp;
        currentHp = nextCurrentHp;
        classLevels = nextAllocation;
        level = nextLevel;
    }

    private boolean sameNonResourceMetrics(Row before,Row after) {
        Map<String,Integer> oldValues = new java.util.HashMap<>(before.values(abilities));
        Map<String,Integer> newValues = new java.util.HashMap<>(after.values(abilities));
        before.resourceKeys().forEach(oldValues::remove);
        after.resourceKeys().forEach(newValues::remove);
        return oldValues.equals(newValues);
    }

    private static boolean sameSpellChoices(Optional<Casting> before,Optional<Casting> after) {
        if (before.isEmpty() || after.isEmpty()) return before.isEmpty() && after.isEmpty();
        Casting a = before.get(), b = after.get();
        return a.ability() == b.ability() && a.cantrips() == b.cantrips()
                && a.preparedSpells() == b.preparedSpells() && a.pactSlots().isPresent() == b.pactSlots().isPresent()
                && b.highestClassSlotLevel() >= a.highestClassSlotLevel();
    }

    /** Trusted rule services determine when a resource is granted or recovered. */
    public void addResource(ResourcePoolSnapshot initial) { resources.add(initial); }
    public int resourceAvailable(DefinitionRef ref) { return resources.available(ref); }
    public void spendResource(DefinitionRef ref, int amount) { resources.spend(ref, amount); }
    public void recoverResource(DefinitionRef ref, int amount) { resources.recover(ref, amount); }

    /** Complete currently supported runtime read/persistence snapshot. */
    public CharacterRuntimeSnapshot runtimeSnapshot() {
        return new CharacterRuntimeSnapshot(snapshot(), resources.snapshot(),classLevels);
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
