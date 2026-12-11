package mir.reactions.featureCPRsToSimulink;

import java.util.Set;
import tools.vitruv.change.composite.MetamodelDescriptor;
import tools.vitruv.change.propagation.ChangePropagationSpecification;
import tools.vitruv.dsls.reactions.runtime.reactions.AbstractReactionsChangePropagationSpecification;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToSimulinkChangePropagationSpecification extends AbstractReactionsChangePropagationSpecification implements ChangePropagationSpecification {
  public FeatureCPRsToSimulinkChangePropagationSpecification() {
    super(MetamodelDescriptor.with(Set.of("http://vitruv.tools/methodologisttemplate/uvl")), 
    	MetamodelDescriptor.with(Set.of("http://www.example.org/simulink")));
  }

  protected RoutinesFacadesProvider createRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    return new mir.routines.featureCPRsToSimulink.FeatureCPRsToSimulinkRoutinesFacadesProvider(executionState);
  }

  protected void setup() {
    addReaction(new mir.reactions.featureToSIM.UVLFeatureInsertedIntoDomainRootReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToSimulink.featureToSIM"))));
    addReaction(new mir.reactions.rootFeatureToSIM.UVLDomainRootInsertedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToSimulink.rootFeatureToSIM"))));
    addReaction(new mir.reactions.featureRemovalToSimulink.UVLFeatureRemovedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToSimulink.featureRemovalToSimulink"))));
  }
}
