package dev.chronicles.engine.domain.campaign;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.rules.RuleMode;
import dev.chronicles.engine.domain.rules.RuleSetRef;
import java.util.Objects;
import java.util.Optional;

/**
 * Structural settings only. For custom progression, the referenced definition
 * must be resolved and validated by the future rules service before play.
 */
public record CampaignSettings(RuleSetRef rules, int maxCharacterLevel,
                               Optional<DefinitionRef> customProgression, int maxSpellLevel,
                               CampaignContentMode contentMode, Optional<DefinitionRef> presentationProfile) {
    /** Legacy settings keep their previous rules and acquire the matching default content mode. */
    public CampaignSettings(RuleSetRef rules, int maxCharacterLevel,
                            Optional<DefinitionRef> customProgression, int maxSpellLevel) {
        this(rules,maxCharacterLevel,customProgression,maxSpellLevel,
                CampaignContentMode.defaultFor(rules.mode()),Optional.empty());
    }
    public CampaignSettings(RuleSetRef rules, int maxCharacterLevel, Optional<DefinitionRef> customProgression) {
        this(rules,maxCharacterLevel,customProgression,9);
    }
    public CampaignSettings {
        Objects.requireNonNull(rules, "rules");
        Objects.requireNonNull(customProgression, "customProgression");
        Objects.requireNonNull(contentMode, "contentMode");
        Objects.requireNonNull(presentationProfile, "presentationProfile");
        if (contentMode.ruleMode() != rules.mode()) {
            throw new IllegalArgumentException("Campaign content mode and rule mode do not match");
        }
        if (contentMode == CampaignContentMode.CLASSIC && presentationProfile.isPresent()) {
            throw new IllegalArgumentException("Classic mode excludes presentation overrides");
        }
        if (contentMode == CampaignContentMode.ADAPTED && presentationProfile.isEmpty()) {
            throw new IllegalArgumentException("Adapted mode requires a pinned presentation profile");
        }
        if (maxCharacterLevel < 1) {
            throw new IllegalArgumentException("Maximum character level must be positive");
        }
        if (maxSpellLevel < 1) {
            throw new IllegalArgumentException("Maximum spell rank must be positive");
        }
        if (rules.mode() == RuleMode.STRICT_DND) {
            if (maxSpellLevel != 9) {
                throw new IllegalArgumentException("Strict D&D uses spell ranks 1–9");
            }
            if (maxCharacterLevel > 20) {
                throw new IllegalArgumentException("Strict D&D cannot exceed level 20");
            }
            if (customProgression.isPresent()) {
                throw new IllegalArgumentException("Strict D&D cannot use custom progression");
            }
        } else if (maxCharacterLevel > 20 && customProgression.isEmpty()) {
            throw new IllegalArgumentException("Custom progression definition required above level 20");
        }
    }
}
