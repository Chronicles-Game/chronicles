package dev.chronicles.engine.domain.checks;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.campaign.CampaignSettings;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;

/** One immutable, resolved custom outcome-rule catalog per campaign/settings.
 * Admission uses the same trusted-service boundary as ApprovedCharacterContent.
 * An owning rule selects the applicable definition before a roll.
 */
public final class CheckRuleCatalog {
    private final UUID campaignId;
    private final CampaignSettings settings;
    private final Map<UUID,CheckOutcomeRule> definitions;
    private CheckRuleCatalog(Campaign campaign,ApprovedCheckRuleContent content) {
        campaignId=campaign.id();
        settings=campaign.settings();
        Map<UUID,CheckOutcomeRule> index=new HashMap<>();
        for(var rule:content.definitions())
            if(index.putIfAbsent(rule.ref().id(),rule)!=null)
                throw new IllegalArgumentException("Duplicate check outcome rule identity: "+rule.ref().id());
        definitions=Map.copyOf(index);
    }
    public static CheckRuleCatalog resolve(Campaign campaign,ApprovedCheckRuleContent approved) {
        Objects.requireNonNull(campaign,"campaign"); Objects.requireNonNull(approved,"approved");
        if(campaign.settings().rules().mode()!=RuleMode.CUSTOM_DND)
            throw new IllegalArgumentException("Strict D&D cannot admit custom check outcome rules");
        if(!campaign.id().equals(approved.campaignId()) || !campaign.settings().rules().equals(approved.rules()))
            throw new IllegalArgumentException("Custom check rule catalog scope or revision mismatch");
        return new CheckRuleCatalog(campaign,approved);
    }
    void validateScope(Campaign campaign) {
        if(!campaign.id().equals(campaignId) || !campaign.settings().equals(settings))
            throw new IllegalArgumentException("Custom check rule catalog scope or settings mismatch");
    }
    CheckOutcomeRule require(DefinitionRef ref,CheckRequest.Kind kind) {
        Objects.requireNonNull(ref,"ref");
        var rule=definitions.get(ref.id());
        if(rule==null || !rule.ref().equals(ref))
            throw new IllegalArgumentException("Unknown check outcome rule or revision: "+ref);
        rule.requireKind(kind);
        return rule;
    }
}
