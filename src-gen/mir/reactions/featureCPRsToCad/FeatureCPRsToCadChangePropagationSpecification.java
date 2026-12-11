package mir.reactions.featureCPRsToCad;

import java.util.Set;
import tools.vitruv.change.composite.MetamodelDescriptor;
import tools.vitruv.change.propagation.ChangePropagationSpecification;
import tools.vitruv.dsls.reactions.runtime.reactions.AbstractReactionsChangePropagationSpecification;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToCadChangePropagationSpecification extends AbstractReactionsChangePropagationSpecification implements ChangePropagationSpecification {
  public FeatureCPRsToCadChangePropagationSpecification() {
    super(MetamodelDescriptor.with(Set.of("http://vitruv.tools/methodologisttemplate/uvl")), 
    	MetamodelDescriptor.with(Set.of("http://demonstrator.kit.edu/cad")));
  }

  protected RoutinesFacadesProvider createRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    return new mir.routines.featureCPRsToCad.FeatureCPRsToCadRoutinesFacadesProvider(executionState);
  }

  protected void setup() {
    addReaction(new mir.reactions.featureToDES.UVLFeatureInsertedIntoDomainRootReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToCad.featureToDES"))));
    addReaction(new mir.reactions.rootFeatureToDES.UVLDomainRootInsertedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToCad.rootFeatureToDES"))));
    addReaction(new mir.reactions.featureToCRASH.UVLFeatureInsertedIntoDomainRootReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToCad.featureToCRASH"))));
    addReaction(new mir.reactions.rootFeatureToCRASH.UVLDomainRootInsertedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToCad.rootFeatureToCRASH"))));
    addReaction(new mir.reactions.featureToKIN.UVLFeatureInsertedIntoDomainRootReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToCad.featureToKIN"))));
    addReaction(new mir.reactions.rootFeatureToKIN.UVLDomainRootInsertedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToCad.rootFeatureToKIN"))));
    addReaction(new mir.reactions.featureToAERO.UVLFeatureInsertedIntoDomainRootReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToCad.featureToAERO"))));
    addReaction(new mir.reactions.rootFeatureToAERO.UVLDomainRootInsertedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToCad.rootFeatureToAERO"))));
    addReaction(new mir.reactions.featureRemovalToCad.UVLFeatureRemovedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToCad.featureRemovalToCad"))));
  }
}
