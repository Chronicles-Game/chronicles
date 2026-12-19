package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.rules.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import java.util.*;

/**
 * Immutable, campaign-scoped catalog. Strict uses built-in SRD definitions only.
 * Custom adds explicitly resolved and structurally supported definitions without
 * silently replacing SRD identities. Unsupported mechanics are not executable.
 */
public final class CharacterCatalog {
    public enum Source { SRD_5_2_1, CAMPAIGN_CUSTOM }

    private final UUID campaignId;
    private final RuleSetRef rules;
    private final Map<UUID,CharacterDefinition> definitions;

    private CharacterCatalog(Campaign campaign, Collection<CharacterDefinition> source) {
        campaignId = campaign.id();
        rules = campaign.settings().rules();
        Map<UUID,CharacterDefinition> index = new LinkedHashMap<>();
        for (CharacterDefinition definition : source) {
            if (index.putIfAbsent(definition.ref().id(),definition) != null) {
                throw new IllegalArgumentException("Duplicate character definition identity: " + definition.ref().id());
            }
        }
        definitions = Collections.unmodifiableMap(index);
        validateReferences();
    }

    /** Server must resolve the pinned D&D-2024 ruleset version before calling. */
    public static CharacterCatalog resolve(Campaign campaign, Optional<ApprovedCharacterContent> custom) {
        Objects.requireNonNull(campaign,"campaign");
        Objects.requireNonNull(custom,"custom");
        List<CharacterDefinition> source = new ArrayList<>(SrdCharacterCatalog.definitions());
        if (custom.isPresent()) {
            if (campaign.settings().rules().mode() == RuleMode.STRICT_DND) {
                throw new IllegalArgumentException("Strict D&D excludes custom character definitions");
            }
            ApprovedCharacterContent bundle = custom.get();
            if (!bundle.campaignId().equals(campaign.id()) || !bundle.rules().equals(campaign.settings().rules())) {
                throw new IllegalArgumentException("Custom character catalog scope or rules revision mismatch");
            }
            source.addAll(bundle.definitions());
        }
        return new CharacterCatalog(campaign,source);
    }

    public void validateScope(Campaign campaign) {
        Objects.requireNonNull(campaign,"campaign");
        if (!campaignId.equals(campaign.id()) || !rules.equals(campaign.settings().rules())) {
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
        return SrdCharacterCatalog.definitions().stream().anyMatch(d -> d.ref().equals(ref))
                ? Source.SRD_5_2_1 : Source.CAMPAIGN_CUSTOM;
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

    private void validateReferences() {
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
                    s.declaredFeaturesByLevel().forEach((level,refs) -> {
                        if (level < c.subclassLevel() || level > c.maximumClassLevel()) {
                            throw new IllegalArgumentException("Subclass feature outside allowed class levels");
                        }
                        validateFeatures(refs,FeatureKind.SUBCLASS_FEATURE);
                    });
                }
                case SpeciesDefinition s -> validateFeatures(s.traitRefs(),FeatureKind.SPECIES_TRAIT);
                case BackgroundDefinition b -> {
                    b.fixedSkills().forEach(ref -> require(ref,SkillDefinition.class));
                    validateFeatures(b.originFeatRefs(),FeatureKind.ORIGIN_FEAT);
                }
                case SkillDefinition ignored -> { }
                case LanguageDefinition ignored -> { }
                case FeatureDefinition ignored -> { }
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
