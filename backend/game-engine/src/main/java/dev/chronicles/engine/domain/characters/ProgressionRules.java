package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.CampaignSettings;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

/** XP and proficiency rules resolved for one campaign. Custom definitions must be
 * resolved from the authorized, versioned catalog by the application, not from client input. */
public final class ProgressionRules {
    // D&D 2024 / SRD 5.2.1, Character Advancement.
    private static final long[] DND_XP = {0,300,900,2700,6500,14000,23000,34000,48000,64000,
            85000,100000,120000,140000,165000,195000,225000,265000,305000,355000};
    private static final List<ProgressionStep> DND_STEPS = IntStream.range(0, DND_XP.length)
            .mapToObj(i -> new ProgressionStep(i + 1, DND_XP[i], 2 + i / 4)).toList();

    private final List<ProgressionStep> steps;
    private final int maximumLevel;

    private ProgressionRules(List<ProgressionStep> steps, int maximumLevel) {
        this.steps = List.copyOf(steps);
        this.maximumLevel = maximumLevel;
        if (maximumLevel > steps.size()) throw new IllegalArgumentException("Progression does not cover campaign level cap");
    }

    public static ProgressionRules resolve(CampaignSettings settings, Optional<CustomProgression> definition) {
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(definition, "definition");
        boolean strict = settings.rules().mode() == RuleMode.STRICT_DND;
        if (strict && definition.isPresent()) throw new IllegalArgumentException("Strict D&D excludes custom progression");
        if (settings.customProgression().isPresent()) {
            CustomProgression custom = definition.orElseThrow(() -> new IllegalArgumentException("Unresolved custom progression"));
            if (!settings.customProgression().get().equals(custom.ref())) {
                throw new IllegalArgumentException("Custom progression revision mismatch");
            }
            return new ProgressionRules(custom.steps(), settings.maxCharacterLevel());
        }
        if (definition.isPresent()) throw new IllegalArgumentException("Unconfigured custom progression");
        // The built-in table is the agreed D&D 2024 baseline. The application is responsible
        // for resolving the pinned ruleset ID/version; this does not support other editions.
        return new ProgressionRules(DND_STEPS, settings.maxCharacterLevel());
    }

    public int maximumLevel() { return maximumLevel; }

    public long xpForLevel(int level) { return step(level).minimumExperience(); }
    public int proficiencyBonus(int level) { return step(level).proficiencyBonus(); }

    private ProgressionStep step(int level) {
        if (level < 1 || level > maximumLevel) throw new IllegalArgumentException("Level outside campaign progression");
        return steps.get(level - 1);
    }
}
