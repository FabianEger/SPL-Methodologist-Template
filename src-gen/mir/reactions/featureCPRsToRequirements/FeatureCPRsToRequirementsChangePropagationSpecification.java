package mir.reactions.featureCPRsToRequirements;

import java.util.Set;
import tools.vitruv.change.composite.MetamodelDescriptor;
import tools.vitruv.change.propagation.ChangePropagationSpecification;
import tools.vitruv.dsls.reactions.runtime.reactions.AbstractReactionsChangePropagationSpecification;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToRequirementsChangePropagationSpecification extends AbstractReactionsChangePropagationSpecification implements ChangePropagationSpecification {
  public FeatureCPRsToRequirementsChangePropagationSpecification() {
    super(MetamodelDescriptor.with(Set.of("http://vitruv.tools/methodologisttemplate/uvl")), 
    	MetamodelDescriptor.with(Set.of("http://vitruv.tools/methodologisttemplate/requirements")));
  }

  protected RoutinesFacadesProvider createRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    return new mir.routines.featureCPRsToRequirements.FeatureCPRsToRequirementsRoutinesFacadesProvider(executionState);
  }

  protected void setup() {
    addReaction(new mir.reactions.featureToPRJ.UVLFeatureInsertedIntoDomainRootReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToRequirements.featureToPRJ"))));
    addReaction(new mir.reactions.rootFeatureToPRJ.UVLDomainRootInsertedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToRequirements.rootFeatureToPRJ"))));
    addReaction(new mir.reactions.featureRemovalToRequirements.UVLFeatureRemovedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToRequirements.featureRemovalToRequirements"))));
  }
}
