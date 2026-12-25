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
    private final Map<DefinitionRef,ApprovedCharacterPresentation.DisplayText> presentation;

    private CharacterCatalog(Campaign campaign, OfficialProfile profile, Collection<CharacterDefinition> source,
                             Optional<ApprovedCharacterPresentation> approvedPresentation) {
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
        Objects.requireNonNull(approvedPresentation,"approved presentation");
        if (!settings.presentationProfile().equals(approvedPresentation.map(ApprovedCharacterPresentation::ref))) {
            throw new IllegalArgumentException("Missing or unexpected presentation profile revision");
        }
        if (approvedPresentation.isPresent()) {
            var bundle = approvedPresentation.orElseThrow();
            if (!campaignId.equals(bundle.campaignId()) || !settings.rules().equals(bundle.rules())) {
                throw new IllegalArgumentException("Character presentation scope or rules revision mismatch");
            }
            bundle.overrides().keySet().forEach(ref -> require(ref,CharacterDefinition.class));
            presentation = bundle.overrides();
        } else {
            presentation = Map.of();
        }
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
        return resolve(campaign,profile,custom,Optional.empty());
    }

    /** Presentation is independently pinned, never used for eligibility or rule lookup. */
    public static CharacterCatalog resolve(Campaign campaign, OfficialProfile profile,
                                           Optional<ApprovedCharacterContent> custom,
                                           Optional<ApprovedCharacterPresentation> presentation) {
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
            Set<UUID> reservedFeatFamilies = new HashSet<>();
            for (CharacterDefinition definition : SrdCharacterCatalog.definitions()) collectFeatFamily(definition,reservedFeatFamilies);
            for (CharacterDefinition definition : Phb2024CharacterCatalog.definitions()) collectFeatFamily(definition,reservedFeatFamilies);
            if (bundle.definitions().stream().filter(FeatureDefinition.class::isInstance).map(FeatureDefinition.class::cast)
                    .anyMatch(f -> f.featRule().flatMap(FeatRule::variant)
                            .filter(v -> reservedFeatFamilies.contains(v.familyId())).isPresent())) {
                throw new IllegalArgumentException("Custom definition cannot extend a reserved official feat family");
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
        return new CharacterCatalog(campaign,profile,source,presentation);
    }

    private static void collectFeatFamily(CharacterDefinition definition,Set<UUID> families) {
        if (definition instanceof FeatureDefinition feature)
            feature.featRule().flatMap(FeatRule::variant).ifPresent(v -> families.add(v.familyId()));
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

    /** Same catalog identities as background and feature references; no second feat catalog. */
    public List<FeatureDefinition> feats() {
        return definitions(FeatureDefinition.class).stream().filter(feature -> feature.kind().isFeat()).toList();
    }

    public <T extends CharacterDefinition> T require(DefinitionRef ref,Class<T> type) {
        Objects.requireNonNull(ref,"definition ref");
        CharacterDefinition definition = definitions.get(ref.id());
        if (definition == null || !definition.ref().equals(ref) || !type.isInstance(definition)) {
            throw new IllegalArgumentException("Unknown character definition, revision or type: " + ref);
        }
        return type.cast(definition);
    }

    /** UI/narration label only; definition names and mechanical identity remain unchanged. */
    public String displayName(DefinitionRef ref) {
        var definition = require(ref,CharacterDefinition.class);
        var text = presentation.get(ref);
        return text == null ? definition.name() : text.name();
    }

    public Optional<String> displayDescription(DefinitionRef ref) {
        require(ref,CharacterDefinition.class);
        return Optional.ofNullable(presentation.get(ref)).flatMap(ApprovedCharacterPresentation.DisplayText::description);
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
        Set<FeatRule.Variant> featVariants = new HashSet<>();
        Map<UUID,FeatureKind> variantCategories = new HashMap<>();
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
                    var parent = require(l.parentSpecies(),SpeciesDefinition.class);
                    validateFeatures(l.declaredFeatureRefs(),FeatureKind.SPECIES_TRAIT);
                    for (var ref : l.declaredFeatureRefs()) {
                        if (parent.traitRefs().contains(ref) && require(ref,FeatureDefinition.class).grantRule()
                                .flatMap(FeatureGrantRule::featGrant).isPresent())
                            throw new IllegalArgumentException("Lineage duplicates a species feat-grant trait");
                    }
                }
                case BackgroundDefinition b -> {
                    b.fixedSkills().forEach(ref -> require(ref,SkillDefinition.class));
                    validateFeatures(b.originFeatRefs(),FeatureKind.ORIGIN_FEAT);
                }
                case SkillDefinition ignored -> { }
                case LanguageDefinition ignored -> { }
                case FeatureDefinition feature -> {
                    feature.featRule().ifPresent(rule -> {
                        rule.validate(this,feature.ref());
                        rule.variant().ifPresent(variant -> {
                            if (!featVariants.add(variant))
                                throw new IllegalArgumentException("Duplicate feat family variant");
                            FeatureKind previous = variantCategories.putIfAbsent(variant.familyId(),feature.kind());
                            if (previous != null && previous != feature.kind())
                                throw new IllegalArgumentException("Inconsistent feat family category");
                        });
                    });
                    feature.grantRule().ifPresent(rule -> {
                        rule.featGrant().flatMap(FeatureGrantRule.FeatGrant::fixedFeat).ifPresent(ref ->
                                validateFeatures(Set.of(ref),FeatureKind.ORIGIN_FEAT));
                        if (rule.featGrant().isPresent() && trainingProfile(feature.ref(),TrainingProfile.Phase.FEATURE).isPresent())
                            throw new IllegalArgumentException("Feat selection milestone cannot silently grant separate training");
                        for (var group : rule.groups()) {
                            for (var option : group.options()) {
                                option.prerequisite().requiredFeatures().forEach(ref -> require(ref,FeatureDefinition.class));
                            }
                        }
                    });
                }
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
                    if (profile.phase()==TrainingProfile.Phase.FEATURE) {
                        var owner = require(profile.owner(),FeatureDefinition.class);
                        if (owner.kind().isFeat() && owner.featRule().flatMap(FeatRule::benefit)
                                .flatMap(FeatBenefit::trainingBenefit).map(FeatBenefit.Training::profile)
                                .filter(profile.ref()::equals).isEmpty())
                            throw new IllegalArgumentException("Feat training profile is not referenced by its benefit");
                    }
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
