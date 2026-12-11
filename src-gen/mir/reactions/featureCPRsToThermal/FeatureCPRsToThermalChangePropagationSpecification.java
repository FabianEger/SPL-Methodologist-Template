package mir.reactions.featureCPRsToThermal;

import java.util.Set;
import tools.vitruv.change.composite.MetamodelDescriptor;
import tools.vitruv.change.propagation.ChangePropagationSpecification;
import tools.vitruv.dsls.reactions.runtime.reactions.AbstractReactionsChangePropagationSpecification;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToThermalChangePropagationSpecification extends AbstractReactionsChangePropagationSpecification implements ChangePropagationSpecification {
  public FeatureCPRsToThermalChangePropagationSpecification() {
    super(MetamodelDescriptor.with(Set.of("http://vitruv.tools/methodologisttemplate/uvl")), 
    	MetamodelDescriptor.with(Set.of("http://vitruv.tools/methodologisttemplate/thermal")));
  }

  protected RoutinesFacadesProvider createRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    return new mir.routines.featureCPRsToThermal.FeatureCPRsToThermalRoutinesFacadesProvider(executionState);
  }

  protected void setup() {
    addReaction(new mir.reactions.featureToTHERMO.UVLFeatureInsertedIntoDomainRootReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToThermal.featureToTHERMO"))));
    addReaction(new mir.reactions.rootFeatureToTHERMO.UVLDomainRootInsertedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToThermal.rootFeatureToTHERMO"))));
    addReaction(new mir.reactions.featureRemovalToThermal.UVLFeatureRemovedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToThermal.featureRemovalToThermal"))));
  }
}
