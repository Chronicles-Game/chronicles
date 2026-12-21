package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.campaign.CampaignSettings;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.rules.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import java.util.*;

/**
 * Immutable, campaign-scoped catalog. Strict uses only the selected official profile.
 * Custom adds explicitly resolved and structurally supported definitions without
 * silently replacing SRD identities. Unsupported mechanics are not executable.
 */
public final class CharacterCatalog {
    public enum Source { SRD_5_2_1, PHB_2024, CAMPAIGN_CUSTOM }
    public enum OfficialProfile { SRD_5_2_1, PHB_2024 }

    private final UUID campaignId;
    private final CampaignSettings settings;
    private final OfficialProfile officialProfile;
    private final Map<UUID,CharacterDefinition> definitions;

    private CharacterCatalog(Campaign campaign, OfficialProfile profile, Collection<CharacterDefinition> source) {
        officialProfile = profile;
        campaignId = campaign.id();
        settings = campaign.settings();
        Map<UUID,CharacterDefinition> index = new LinkedHashMap<>();
        for (CharacterDefinition definition : source) {
            if (index.putIfAbsent(definition.ref().id(),definition) != null) {
                throw new IllegalArgumentException("Duplicate character definition identity: " + definition.ref().id());
            }
        }
        definitions = Collections.unmodifiableMap(index);
        validateReferences();
    }

    /** Backward-compatible SRD profile for existing callers. */
    public static CharacterCatalog resolve(Campaign campaign, Optional<ApprovedCharacterContent> custom) {
        return resolve(campaign,OfficialProfile.SRD_5_2_1,custom);
    }

    /** Trusted server resolver must pin the official profile to the campaign ruleset
     * version. Never let a player or AI choose a different profile per command. */
    public static CharacterCatalog resolve(Campaign campaign, OfficialProfile profile,
                                           Optional<ApprovedCharacterContent> custom) {
        Objects.requireNonNull(campaign,"campaign");
        Objects.requireNonNull(profile,"profile");
        Objects.requireNonNull(custom,"custom");
        List<CharacterDefinition> source = new ArrayList<>(SrdCharacterCatalog.definitions());
        if (profile == OfficialProfile.PHB_2024) source.addAll(Phb2024CharacterCatalog.definitions());
        if (custom.isPresent()) {
            if (campaign.settings().rules().mode() == RuleMode.STRICT_DND) {
                throw new IllegalArgumentException("Strict D&D excludes custom character definitions");
            }
            ApprovedCharacterContent bundle = custom.get();
            if (!bundle.campaignId().equals(campaign.id()) || !bundle.rules().equals(campaign.settings().rules())) {
                throw new IllegalArgumentException("Custom character catalog scope or rules revision mismatch");
            }
            // Reserve official identities even when an official extension is disabled.
            Set<UUID> reserved = new HashSet<>();
            SrdCharacterCatalog.definitions().forEach(d -> reserved.add(d.ref().id()));
            Phb2024CharacterCatalog.definitions().forEach(d -> reserved.add(d.ref().id()));
            if (bundle.definitions().stream().anyMatch(d -> reserved.contains(d.ref().id()))) {
                throw new IllegalArgumentException("Custom definition cannot replace a reserved official identity");
            }
            // A custom table must be valid over its complete declared range.
            for (CharacterDefinition definition : bundle.definitions()) {
                switch (definition) {
                    case ClassDefinition c -> c.numericProgression().ifPresent(p -> validateRankCap(p,campaign.settings().maxSpellLevel()));
                    case SubclassDefinition sub -> sub.numericProgression().ifPresent(p -> validateRankCap(p,campaign.settings().maxSpellLevel()));
                    case MulticlassSlotsDefinition table -> table.levels().forEach(slots -> slots.requireRankCap(campaign.settings().maxSpellLevel()));
                    default -> { }
                }
            }
            source.addAll(bundle.definitions());
        }
        return new CharacterCatalog(campaign,profile,source);
    }

    private static void validateRankCap(ClassNumericProgression progression,int cap) {
        for (var row : progression.rows()) row.casting().ifPresent(casting -> casting.requireRankCap(cap));
    }

    public OfficialProfile officialProfile() { return officialProfile; }

    public void validateScope(Campaign campaign) {
        Objects.requireNonNull(campaign,"campaign");
        if (!campaignId.equals(campaign.id()) || !settings.equals(campaign.settings())) {
            throw new IllegalArgumentException("Character catalog scope or rules revision mismatch");
        }
    }

    public <T extends CharacterDefinition> List<T> definitions(Class<T> type) {
        return definitions.values().stream().filter(type::isInstance).map(type::cast).toList();
    }

    public <T extends CharacterDefinition> T require(DefinitionRef ref,Class<T> type) {
        Objects.requireNonNull(ref,"definition ref");
        CharacterDefinition definition = definitions.get(ref.id());
        if (definition == null || !definition.ref().equals(ref) || !type.isInstance(definition)) {
            throw new IllegalArgumentException("Unknown character definition, revision or type: " + ref);
        }
        return type.cast(definition);
    }

    /** Provenance is determined by the actual resolved identity, not a display name. */
    public Source sourceOf(DefinitionRef ref) {
        require(ref,CharacterDefinition.class);
        if (SrdCharacterCatalog.definitions().stream().anyMatch(d -> d.ref().equals(ref))) return Source.SRD_5_2_1;
        if (Phb2024CharacterCatalog.definitions().stream().anyMatch(d -> d.ref().equals(ref))) return Source.PHB_2024;
        return Source.CAMPAIGN_CUSTOM;
    }

    public List<LineageDefinition> lineagesFor(DefinitionRef species) {
        require(species,SpeciesDefinition.class);
        return definitions(LineageDefinition.class).stream().filter(l -> l.parentSpecies().equals(species)).toList();
    }

    /** A species with lineage options requires exactly one. The selection is
     * independent of appearance text and cannot reference another species. */
    public Optional<LineageDefinition> validateLineage(DefinitionRef species,Optional<DefinitionRef> selected) {
        Objects.requireNonNull(selected,"selected lineage");
        List<LineageDefinition> choices = lineagesFor(species);
        if (selected.isEmpty()) {
            if (!choices.isEmpty()) throw new IllegalArgumentException("Species requires a lineage selection");
            return Optional.empty();
        }
        LineageDefinition choice = require(selected.get(),LineageDefinition.class);
        if (!choices.contains(choice)) throw new IllegalArgumentException("Lineage is not available for this species");
        return Optional.of(choice);
    }

    /** Eligibility by class level, NOT total character level. */
    public List<SubclassDefinition> eligibleSubclasses(DefinitionRef parent,int classLevel) {
        ClassDefinition definition = require(parent,ClassDefinition.class);
        if (classLevel < 1 || classLevel > definition.maximumClassLevel()) {
            throw new IllegalArgumentException("Invalid class level");
        }
        if (definition.subclassLevel() == 0 || classLevel < definition.subclassLevel()) return List.of();
        return definitions(SubclassDefinition.class).stream().filter(s -> s.parentClass().equals(parent)).toList();
    }

    public void validateSubclass(DefinitionRef parent,int classLevel,DefinitionRef subclass) {
        SubclassDefinition chosen = require(subclass,SubclassDefinition.class);
        if (!eligibleSubclasses(parent,classLevel).contains(chosen)) {
            throw new IllegalArgumentException("Subclass not available for that class and level");
        }
    }

    public DefinitionRef commonLanguage() {
        return SrdCharacterCatalog.ref("language","Common");
    }

    ClassNumericProgression.SpellSlots multiclassSlots(int effectiveLevel) {
        List<MulticlassSlotsDefinition> custom = definitions(MulticlassSlotsDefinition.class);
        var slots = custom.isEmpty() ? OfficialNumericProgression.fullCasterSlots(effectiveLevel)
                : custom.getFirst().at(effectiveLevel);
        slots.requireRankCap(settings.maxSpellLevel());
        return slots;
    }

    public Optional<TrainingProfile> trainingProfile(DefinitionRef owner,TrainingProfile.Phase phase) {
        require(owner,TrainingProfile.ownerType(phase));
        return definitions(TrainingProfile.class).stream().filter(p -> p.owner().equals(owner) && p.phase()==phase).findFirst();
    }

    public Optional<EmptyStartingEquipment> emptyStartingEquipment(DefinitionRef owner) {
        CharacterDefinition definition = require(owner, CharacterDefinition.class);
        if (!(definition instanceof ClassDefinition || definition instanceof BackgroundDefinition)) {
            throw new IllegalArgumentException("Starting equipment owner must be a class or background");
        }
        return definitions(EmptyStartingEquipment.class).stream().filter(p -> p.owner().equals(owner)).findFirst();
    }

    public Optional<StartingResourcePolicy> startingResourcePolicy(DefinitionRef owner) {
        CharacterDefinition definition = require(owner, CharacterDefinition.class);
        if (!(definition instanceof ClassDefinition || definition instanceof SubclassDefinition)) {
            throw new IllegalArgumentException("Starting resource owner must be class or subclass");
        }
        return definitions(StartingResourcePolicy.class).stream().filter(p -> p.owner().equals(owner)).findFirst();
    }

    private void validateReferences() {
        Set<DefinitionRef> resourcePolicyOwners = new HashSet<>();
        Set<DefinitionRef> equipmentOwners = new HashSet<>();
        Set<List<Object>> profileKeys = new HashSet<>();
        Set<DefinitionRef> trainingChoices = new HashSet<>();
        if(definitions(MulticlassSlotsDefinition.class).size()>1) {
            throw new IllegalArgumentException("Multiple shared multiclass slot tables");
        }
        for (CharacterDefinition definition : definitions.values()) {
            switch (definition) {
                case ClassDefinition c -> {
                    c.skillOptions().forEach(ref -> require(ref,SkillDefinition.class));
                    c.declaredFeaturesByLevel().values().forEach(refs -> validateFeatures(refs,FeatureKind.CLASS_FEATURE));
                    if (c.subclassLevel() > 0 && definitions(SubclassDefinition.class).stream()
                            .noneMatch(s -> s.parentClass().equals(c.ref()))) {
                        throw new IllegalArgumentException("Class requires at least one subclass definition");
                    }
                }
                case SubclassDefinition s -> {
                    ClassDefinition c = require(s.parentClass(),ClassDefinition.class);
                    if (c.subclassLevel() == 0) throw new IllegalArgumentException("Class does not allow subclasses");
                    s.numericProgression().ifPresent(p -> {
                        p.requireCoverage(c.subclassLevel(),c.maximumClassLevel());
                        c.numericProgression().ifPresent(base -> {
                            for (var row : p.rows()) {
                                if (row.casting().isPresent() && base.at(row.level()).casting().isPresent()) {
                                    throw new IllegalArgumentException("Ambiguous class and subclass casting tables");
                                }
                            }
                        });
                    });
                    s.declaredFeaturesByLevel().forEach((level,refs) -> {
                        if (level < c.subclassLevel() || level > c.maximumClassLevel()) {
                            throw new IllegalArgumentException("Subclass feature outside allowed class levels");
                        }
                        validateFeatures(refs,FeatureKind.SUBCLASS_FEATURE);
                    });
                }
                case SpeciesDefinition s -> validateFeatures(s.traitRefs(),FeatureKind.SPECIES_TRAIT);
                case LineageDefinition l -> {
                    require(l.parentSpecies(),SpeciesDefinition.class);
                    validateFeatures(l.declaredFeatureRefs(),FeatureKind.SPECIES_TRAIT);
                }
                case BackgroundDefinition b -> {
                    b.fixedSkills().forEach(ref -> require(ref,SkillDefinition.class));
                    validateFeatures(b.originFeatRefs(),FeatureKind.ORIGIN_FEAT);
                }
                case SkillDefinition ignored -> { }
                case LanguageDefinition ignored -> { }
                case FeatureDefinition feature -> feature.grantRule().ifPresent(rule -> {
                    for (var group : rule.groups()) {
                        for (var option : group.options()) {
                            option.prerequisite().requiredFeatures().forEach(ref -> require(ref,FeatureDefinition.class));
                        }
                    }
                });
                case MulticlassSlotsDefinition ignored -> { }
                case TrainingDefinition training -> training.validate(this);
                case EmptyStartingEquipment policy -> {
                    var owner = require(policy.owner(), CharacterDefinition.class);
                    if (!(owner instanceof ClassDefinition || owner instanceof BackgroundDefinition)
                            || sourceOf(policy.owner()) != Source.CAMPAIGN_CUSTOM) {
                        throw new IllegalArgumentException("Empty equipment policy is only for approved custom class/background");
                    }
                    if (!equipmentOwners.add(policy.owner())) throw new IllegalArgumentException("Duplicate starting equipment policy");
                }
                case StartingResourcePolicy policy -> {
                    var owner = require(policy.owner(), CharacterDefinition.class);
                    if (sourceOf(policy.owner()) != Source.CAMPAIGN_CUSTOM) {
                        throw new IllegalArgumentException("Starting resource policy requires custom owner");
                    }
                    Optional<ClassNumericProgression> numeric;
                    if (owner instanceof ClassDefinition cls) numeric = cls.numericProgression();
                    else if (owner instanceof SubclassDefinition sub &&
                            require(sub.parentClass(), ClassDefinition.class).subclassLevel() == 1) numeric = sub.numericProgression();
                    else throw new IllegalArgumentException("Invalid starting resource owner");
                    var row = numeric.orElseThrow(() -> new IllegalArgumentException("Missing numeric table for starting resource policy")).at(1);
                    if (!row.resourceKeys().equals(policy.balances().keySet())) {
                        throw new IllegalArgumentException("Starting resource policy must cover exactly the initial metrics");
                    }
                    if (!resourcePolicyOwners.add(policy.owner())) throw new IllegalArgumentException("Duplicate starting resource policy");
                }
                case TrainingProfile profile -> {
                    if (!profileKeys.add(List.of(profile.owner(),profile.phase())))
                        throw new IllegalArgumentException("Duplicate training profile");
                    for (var choice : profile.choices()) if (!trainingChoices.add(choice.ref()))
                        throw new IllegalArgumentException("Duplicate catalog training choice identity");
                    profile.validate(this);
                }
            }
        }
    }

    private void validateFeatures(Set<DefinitionRef> refs,FeatureKind kind) {
        for (DefinitionRef ref : refs) {
            if (require(ref,FeatureDefinition.class).kind() != kind) {
                throw new IllegalArgumentException("Character feature has the wrong kind");
            }
        }
    }
}
