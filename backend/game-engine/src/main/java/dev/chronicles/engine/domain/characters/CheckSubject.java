package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.Campaign;
import dev.chronicles.engine.domain.common.DefinitionRef;
import java.util.*;

/** Internal read view taken immediately before a check, not a client-supplied stat block.
 * Character reads must be serialized by the application with runtime mutations.
 */
public final class CheckSubject {
    private final Campaign campaign;
    private final UUID id;
    private final AbilityScores abilities;
    private final int proficiencyBonus;
    private final CharacterCatalog catalog;
    private final ProficiencyState ledger;
    private final Map<DefinitionRef,ProficiencyRank> creatureRanks;
    private final boolean trainingComplete;

    private CheckSubject(Campaign campaign,UUID id,AbilityScores abilities,int bonus,
                         CharacterCatalog catalog,ProficiencyState ledger,
                         Map<DefinitionRef,ProficiencyRank> creatureRanks,boolean trainingComplete) {
        this.campaign=Objects.requireNonNull(campaign);
        this.id=Objects.requireNonNull(id);
        this.abilities=Objects.requireNonNull(abilities);
        if (bonus<0) throw new IllegalArgumentException("Negative proficiency bonus");
        this.proficiencyBonus=bonus;
        this.catalog=catalog;
        if (catalog!=null) catalog.validateScope(campaign);
        this.ledger=ledger;
        this.creatureRanks=Map.copyOf(creatureRanks);
        this.trainingComplete=trainingComplete;
    }

    /** Uses exactly the runtime character's pinned campaign, catalog and progression. */
    public static CheckSubject fromCharacter(CharacterState state) {
        Objects.requireNonNull(state);
        var snapshot=state.runtimeSnapshot();
        return new CheckSubject(state.projectionCampaign(),state.id(),snapshot.character().abilities(),
                state.proficiencyBonus(),state.projectionCatalog().orElse(null),snapshot.proficiencies(),
                Map.of(),snapshot.origin().isPresent());
    }

    /** Adapter for a trusted, already-resolved NPC/monster stat block. The owning
     * service must establish definition provenance, exact stats, and eligibility.
     * CreatureDefinition currently stores only the catalog header.
     */
    public static CheckSubject fromCreature(Campaign campaign,CharacterCatalog catalog,CreatureInstance creature,
                                            AbilityScores abilities,int bonus,
                                            Map<DefinitionRef,ProficiencyRank> ranks) {
        Objects.requireNonNull(catalog).validateScope(campaign);
        if (!campaign.id().equals(Objects.requireNonNull(creature).campaignId()))
            throw new IllegalArgumentException("Creature belongs to another campaign");
        var copied=Map.copyOf(ranks);
        copied.forEach((ref,rank)-> {
            var d=catalog.require(ref,CharacterDefinition.class);
            if (!(d instanceof SkillDefinition) && !(d instanceof TrainingDefinition t
                    && (t.kind()==TrainingDefinition.Kind.TOOL || t.kind()==TrainingDefinition.Kind.SAVING_THROW)))
                throw new IllegalArgumentException("Not a check proficiency");
            ProficiencyState.validateTarget(catalog,ref,rank);
        });
        return new CheckSubject(campaign,creature.id(),abilities,bonus,catalog,null,copied,true);
    }

    public Campaign campaign() { return campaign; }
    public UUID id() { return id; }
    public AbilityScores abilities() { return abilities; }
    public int proficiencyBonus() { return proficiencyBonus; }

    public CharacterCatalog requireCatalog() {
        if (catalog==null) throw new IllegalArgumentException("Check requires a pinned catalog");
        return catalog;
    }
    public ProficiencyRank rank(DefinitionRef ref) {
        var cat=requireCatalog();
        cat.require(ref,CharacterDefinition.class);
        var rank=ledger==null?creatureRanks.getOrDefault(ref,ProficiencyRank.NONE):ledger.rank(cat,ref);
        if (rank==ProficiencyRank.NONE && !trainingComplete)
            throw new IllegalArgumentException("Missing proficiency evidence for legacy runtime");
        return rank;
    }

    public ProficiencyState.ToolSkillTraining toolSkillTraining(DefinitionRef skill,DefinitionRef tool) {
        var cat=requireCatalog();
        cat.require(skill,SkillDefinition.class);
        if (cat.require(tool,TrainingDefinition.class).kind()!=TrainingDefinition.Kind.TOOL)
            throw new IllegalArgumentException("Expected individual tool");
        var a=rank(skill); var b=rank(tool);
        return ProficiencyState.combineToolSkillTraining(a,b);
    }
    public DefinitionRef perceptionRef() {
        var ref=SrdCharacterCatalog.ref("skill","Perception");
        requireCatalog().require(ref,SkillDefinition.class);
        return ref;
    }
}
