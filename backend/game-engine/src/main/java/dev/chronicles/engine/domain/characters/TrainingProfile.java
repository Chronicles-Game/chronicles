package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.common.DomainValidation;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import java.util.*;

/** Approved fixed grants and mandatory choices for one source and acquisition phase. */
public record TrainingProfile(DefinitionRef ref,String name,DefinitionRef owner,Phase phase,
                              Map<DefinitionRef,ProficiencyRank> fixed,List<Choice> choices)
        implements CharacterDefinition {
    public enum Phase { CLASS_START, MULTICLASS, BACKGROUND, SPECIES, LINEAGE, FEATURE, ORIGIN_LANGUAGE }
    public enum Options { EXPLICIT, ALL_SKILLS, ALL_SKILLS_AND_TOOLS, ALL_LANGUAGES, TOOL_GROUPS }
    public record Choice(DefinitionRef ref,ProficiencyRank rank,int count,Options kind,Set<DefinitionRef> options) {
        public Choice {
            Objects.requireNonNull(ref); Objects.requireNonNull(rank); Objects.requireNonNull(kind);
            options = Set.copyOf(options);
            if (count < 1 || rank == ProficiencyRank.NONE
                    || ((kind == Options.EXPLICIT || kind == Options.TOOL_GROUPS) == options.isEmpty()))
                throw new IllegalArgumentException("Invalid proficiency choice");
        }
        public Set<DefinitionRef> candidates(CharacterCatalog catalog) {
            return switch (kind) {
                case EXPLICIT -> options;
                case ALL_SKILLS -> catalog.definitions(SkillDefinition.class).stream()
                        .map(SkillDefinition::ref).collect(java.util.stream.Collectors.toUnmodifiableSet());
                case ALL_SKILLS_AND_TOOLS -> catalog.definitions(CharacterDefinition.class).stream()
                        .filter(d -> d instanceof SkillDefinition || d instanceof TrainingDefinition t && t.kind()==TrainingDefinition.Kind.TOOL)
                        .map(CharacterDefinition::ref).collect(java.util.stream.Collectors.toUnmodifiableSet());
                case ALL_LANGUAGES -> catalog.definitions(LanguageDefinition.class).stream()
                        .map(LanguageDefinition::ref).collect(java.util.stream.Collectors.toUnmodifiableSet());
                case TOOL_GROUPS -> catalog.definitions(TrainingDefinition.class).stream()
                        .filter(d -> d.kind()==TrainingDefinition.Kind.TOOL && !Collections.disjoint(d.groups(),options))
                        .map(TrainingDefinition::ref).collect(java.util.stream.Collectors.toUnmodifiableSet());
            };
        }
        public Set<DefinitionRef> eligible(CharacterCatalog catalog,ProficiencyState current) {
            var result = new HashSet<>(candidates(catalog));
            result.removeIf(target -> rank == ProficiencyRank.EXPERTISE
                    ? current.rank(catalog,target) != ProficiencyRank.PROFICIENT
                    : current.rank(catalog,target).ordinal() >= rank.ordinal());
            return Set.copyOf(result);
        }
    }
    public TrainingProfile {
        Objects.requireNonNull(ref); Objects.requireNonNull(owner); Objects.requireNonNull(phase);
        name = DomainValidation.nonBlank(name,"training profile name");
        fixed = Map.copyOf(fixed); choices = List.copyOf(choices);
        if (phase == Phase.ORIGIN_LANGUAGE) throw new IllegalArgumentException("Origin language is not a profile");
        if (choices.stream().map(Choice::ref).distinct().count() != choices.size())
            throw new IllegalArgumentException("Duplicate training choice identity");
    }
    static Class<? extends CharacterDefinition> ownerType(Phase phase) {
        return switch (phase) {
            case CLASS_START,MULTICLASS -> ClassDefinition.class;
            case BACKGROUND -> BackgroundDefinition.class;
            case SPECIES -> SpeciesDefinition.class;
            case LINEAGE -> LineageDefinition.class;
            case FEATURE -> FeatureDefinition.class;
            case ORIGIN_LANGUAGE -> LanguageDefinition.class;
        };
    }
    void validate(CharacterCatalog catalog) {
        catalog.require(owner,ownerType(phase));
        fixed.forEach((target,rank) -> validateTarget(catalog,target,rank));
        for (Choice choice : choices) {
            if (choice.kind()==Options.TOOL_GROUPS) for (var option : choice.options()) {
                if (catalog.require(option,TrainingDefinition.class).kind()!=TrainingDefinition.Kind.TOOL_GROUP)
                    throw new IllegalArgumentException("Expected tool group");
            }
            var options = choice.candidates(catalog);
            if (options.size()<choice.count()) throw new IllegalArgumentException("Insufficient catalog choices");
            options.forEach(target -> validateTarget(catalog,target,choice.rank()));
        }
    }
    private void validateTarget(CharacterCatalog catalog,DefinitionRef target,ProficiencyRank rank) {
        ProficiencyState.validateTarget(catalog,target,rank);
        if (phase == Phase.MULTICLASS && catalog.require(target,CharacterDefinition.class) instanceof TrainingDefinition d
                && d.kind()==TrainingDefinition.Kind.SAVING_THROW
                && catalog.sourceOf(owner)!=CharacterCatalog.Source.CAMPAIGN_CUSTOM)
            throw new IllegalArgumentException("Official multiclass does not grant saving throws");
    }
}
