package mir.reactions.featureCPRsToElectrical;

import java.util.Set;
import tools.vitruv.change.composite.MetamodelDescriptor;
import tools.vitruv.change.propagation.ChangePropagationSpecification;
import tools.vitruv.dsls.reactions.runtime.reactions.AbstractReactionsChangePropagationSpecification;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToElectricalChangePropagationSpecification extends AbstractReactionsChangePropagationSpecification implements ChangePropagationSpecification {
  public FeatureCPRsToElectricalChangePropagationSpecification() {
    super(MetamodelDescriptor.with(Set.of("http://vitruv.tools/methodologisttemplate/uvl")), 
    	MetamodelDescriptor.with(Set.of("http://vitruv.tools/methodologisttemplate/electrical")));
  }

  protected RoutinesFacadesProvider createRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    return new mir.routines.featureCPRsToElectrical.FeatureCPRsToElectricalRoutinesFacadesProvider(executionState);
  }

  protected void setup() {
    addReaction(new mir.reactions.featureToELEC.UVLFeatureInsertedIntoDomainRootReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToElectrical.featureToELEC"))));
    addReaction(new mir.reactions.rootFeatureToELEC.UVLDomainRootInsertedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToElectrical.rootFeatureToELEC"))));
    addReaction(new mir.reactions.featureRemovalToElectrical.UVLFeatureRemovedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("featureCPRsToElectrical.featureRemovalToElectrical"))));
  }
}
