package dev.chronicles.engine.domain.characters;

import dev.chronicles.engine.domain.campaign.*;
import dev.chronicles.engine.domain.characters.CharacterCreation.*;
import dev.chronicles.engine.domain.characters.CharacterCreationPipeline.*;
import dev.chronicles.engine.domain.characters.CharacterDefinition.*;
import dev.chronicles.engine.domain.characters.modifiers.*;
import dev.chronicles.engine.domain.characters.naming.*;
import dev.chronicles.engine.domain.common.DefinitionRef;
import dev.chronicles.engine.domain.rules.RuleMode;
import java.util.*;
import static dev.chronicles.engine.domain.characters.CharacterCatalogChecks.*;

/** Cross-component acceptance scenarios. These do not simulate missing rule systems. */
public final class CharacterSystemAcceptanceChecks {
    public static void approvedCustomLifecycleSurvivesSnapshotAndRestore() {
        var f = CharacterCreationPipelineChecks.fixture(true);
        var customNames = new NameProfile("moonkin_test","Moonkin",List.of("Lunara"),List.of(),List.of(),
                List.of(),Map.of(NameTemplate.READY,1));
        var nameCatalog = NameProfileCatalog.resolve(f.campaign(),f.catalog(),List.of(customNames),
                Map.of(f.species().ref(),customNames.id()));
        var generator = new NameGenerator(nameCatalog,new Random(97));
        var generated = generator.generate(new NameGenerationRequest(Optional.of(f.species().ref()),Optional.empty()));
        equal("Lunara",generated.name());
        var profile = new CharacterProfile(generated.name(),Optional.of("Silver"),OptionalInt.empty(),
                Optional.empty(),Optional.of("Private history"),Optional.empty(),Optional.empty(),Optional.empty(),
                Optional.empty(),Optional.empty(),Map.of());
        var preview = CharacterCreationPipeline.preview(f.campaign(),f.catalog(),f.draft(),List.of(),Optional.empty());
        equal(true,preview.supported());
        UUID id = UUID.randomUUID();
        var state = CharacterCreationPipeline.create(f.campaign(),f.catalog(),id,
                new Request(f.draft(),profile,f.training(),f.features()),List.of(),Optional.empty());
        var initial = CharacterSheetProjector.project(state);
        equal("Lunara Silver",initial.summary().displayName());
        equal(14,initial.hitPoints().current());
        equal(1,initial.progression().level());
        equal(preview.origin(),state.origin().orElseThrow());

        var pool = CharacterCapacity.metricResourceRef(f.cls().ref(),"astral.points");
        state.receiveTemporaryHp(4,false);
        state.applyResolvedDamage(9);
        state.heal(2);
        state.spendResource(pool,1);
        state.awardExperience(300);
        state.advanceNumeric(1,f.cls().ref());
        state.receiveTemporaryHp(2,false);
        equal(2,state.level());
        equal(24,state.maximumHp()); equal(19,state.currentHp()); equal(2,state.temporaryHp());
        equal(1,state.resourceAvailable(pool)); // spent count preserved when capacity grows
        equal(300L,state.experiencePoints());
        var saved = state.runtimeSnapshot();
        var sheet = CharacterSheetProjector.project(state);
        var restored = CharacterState.restore(f.campaign(),saved,Optional.empty(),f.catalog());
        equal(saved,restored.runtimeSnapshot());
        equal(sheet,CharacterSheetProjector.project(restored));
        equal(id,restored.id()); equal(profile,restored.profile());
        equal(preview.origin(),restored.origin().orElseThrow());
        equal(Set.of(f.feature().ref()),restored.acquiredFeatureRefs());
        equal(ProficiencyRank.PROFICIENT,restored.proficiencies().rank(f.catalog(),f.chosenSkill()));
        equal(false,sheet.summary().toString().contains("Private history"));
        equal(14,initial.hitPoints().current());
    }

    public static void officialClassPreviewsAndMandatoryBlockersAcrossProfilesAndModes() {
        int combinations = 0;
        for (var mode : RuleMode.values()) {
            for (var profile : CharacterCatalog.OfficialProfile.values()) {
                var campaign = campaign(mode);
                var catalog = CharacterCatalog.resolve(campaign,profile,Optional.empty());
                var species = named(catalog,SpeciesDefinition.class,"Human");
                var bg = named(catalog,BackgroundDefinition.class,"Criminal");
                var names = NameProfileCatalog.resolve(campaign,catalog);
                for (var cls : catalog.definitions(ClassDefinition.class)) {
                    var skills = cls.skillOptions().stream().filter(s -> !bg.fixedSkills().contains(s))
                            .sorted(Comparator.comparing(DefinitionRef::id)).limit(cls.skillChoiceCount()).toList();
                    var draft = new Draft(cls.ref(),Optional.empty(),species.ref(),Size.MEDIUM,bg.ref(),
                            AbilityMethod.STANDARD_ARRAY,new AbilityScores(15,14,13,12,10,8),
                            CharacterCreationChecks.increases(),skills,CharacterCreationChecks.languages(catalog));
                    var preview = CharacterCreationPipeline.preview(campaign,catalog,draft,List.of(),Optional.empty());
                    equal(false,preview.supported());
                    equal(2L,preview.blockers().stream().filter(b -> b.code()==BlockerCode.STARTING_EQUIPMENT).count());
                    equal(true,preview.blockers().stream().anyMatch(b -> b.code()==BlockerCode.ORIGIN_FEAT));
                    equal(true,preview.blockers().stream().anyMatch(b -> b.code()==BlockerCode.ORIGIN_FEATURE));
                    var generated = new NameGenerator(names,new Random(42)).generate(
                            new NameGenerationRequest(Optional.of(species.ref()),Optional.empty()));
                    reject(() -> CharacterCreationPipeline.create(campaign,catalog,UUID.randomUUID(),
                            new Request(draft,CharacterProfile.fromDisplayName(generated.name()),Map.of(),Map.of()),
                            List.of(),Optional.empty()));
                    combinations++;
                }
            }
        }
        equal(48,combinations);
    }

    public static void rejectedCommandsLeaveProjectionAndAuthoritativeSnapshotUnchanged() {
        var f = CharacterCreationPipelineChecks.fixture(true);
        var state = CharacterCreationPipeline.create(f.campaign(),f.catalog(),UUID.randomUUID(),
                f.request(),List.of(),Optional.empty());
        var saved = state.runtimeSnapshot();
        var sheet = CharacterSheetProjector.project(state);
        var pool = CharacterCapacity.metricResourceRef(f.cls().ref(),"astral.points");
        reject(() -> state.spendResource(pool,2));
        reject(() -> state.awardExperience(-1));
        reject(() -> state.applyResolvedDamage(-1));
        reject(() -> state.heal(-1));
        reject(() -> state.advanceNumeric(1,f.cls().ref())); // insufficient XP
        reject(() -> state.advanceNumeric(2,f.cls().ref())); // stale request
        reject(() -> state.spendResource(new DefinitionRef(pool.id(),pool.revision()+1),1));
        var wrongScope = new ModifierSource(UUID.randomUUID(),state.id(),UUID.randomUUID(),
                ModifierSource.Kind.ACTIVE_EFFECT,ref());
        var bundle = new ModifierBundle(wrongScope,Optional.empty(),0,0,List.of(
                new Modifier.Numeric("speed",ModifierTarget.WALK_SPEED,ModifierCondition.ALWAYS,
                        Modifier.Operation.ADD,5,0)));
        reject(() -> CharacterSheetProjector.project(state,Set.of(),List.of(bundle)));
        equal(saved,state.runtimeSnapshot());
        equal(sheet,CharacterSheetProjector.project(state));
    }

    public static void restoreRejectsWrongCatalogScopeRevisionAndCapacityWithoutChangingOriginal() {
        var f = CharacterCreationPipelineChecks.fixture(true);
        var state = CharacterCreationPipeline.create(f.campaign(),f.catalog(),UUID.randomUUID(),
                f.request(),List.of(),Optional.empty());
        var saved = state.runtimeSnapshot();
        var wrong = campaign(RuleMode.CUSTOM_DND);
        reject(() -> CharacterState.restore(wrong,saved,Optional.empty(),f.catalog()));
        reject(() -> CharacterState.restore(f.campaign(),saved,Optional.empty(),baseline(f.campaign())));
        var current = saved.origin().orElseThrow();
        var invalid = new CharacterOrigin(current.startingClass(),current.startingSubclass(),
                new DefinitionRef(current.species().id(),current.species().revision()+1),current.size(),
                current.background(),current.lineage(),current.lineageSpellcastingAbility(),
                current.initialClassSkills(),current.additionalLanguages());
        reject(() -> CharacterState.restore(f.campaign(),new CharacterRuntimeSnapshot(saved.character(),saved.resources(),
                saved.classLevels(),saved.featureAcquisitions(),saved.proficiencies(),saved.profile(),Optional.of(invalid)),
                Optional.empty(),f.catalog()));
        var pool = saved.resources().getFirst();
        var forged = new ArrayList<>(saved.resources());
        forged.set(0,new ResourcePoolSnapshot(pool.ref(),pool.capacity()+1,pool.available()));
        reject(() -> CharacterState.restore(f.campaign(),new CharacterRuntimeSnapshot(saved.character(),forged,
                saved.classLevels(),saved.featureAcquisitions(),saved.proficiencies(),saved.profile(),saved.origin()),
                Optional.empty(),f.catalog()));
        equal(saved,state.runtimeSnapshot());
    }
}
