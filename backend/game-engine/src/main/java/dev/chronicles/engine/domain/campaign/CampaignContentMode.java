package dev.chronicles.engine.domain.campaign;

import dev.chronicles.engine.domain.rules.RuleMode;

/** Campaign presentation policy; never replaces the authoritative rule mode. */
public enum CampaignContentMode {
    CLASSIC(RuleMode.STRICT_DND),
    ADAPTED(RuleMode.STRICT_DND),
    HOMEBREW(RuleMode.CUSTOM_DND);

    private final RuleMode ruleMode;
    CampaignContentMode(RuleMode ruleMode) { this.ruleMode = ruleMode; }
    public RuleMode ruleMode() { return ruleMode; }
    static CampaignContentMode defaultFor(RuleMode mode) {
        return mode == RuleMode.STRICT_DND ? CLASSIC : HOMEBREW;
    }
}
