package mir.reactions.uvlToUvlKARaceIng;

import java.util.Set;
import tools.vitruv.change.composite.MetamodelDescriptor;
import tools.vitruv.change.propagation.ChangePropagationSpecification;
import tools.vitruv.dsls.reactions.runtime.reactions.AbstractReactionsChangePropagationSpecification;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class UvlToUvlKARaceIngChangePropagationSpecification extends AbstractReactionsChangePropagationSpecification implements ChangePropagationSpecification {
  public UvlToUvlKARaceIngChangePropagationSpecification() {
    super(MetamodelDescriptor.with(Set.of("http://vitruv.tools/methodologisttemplate/uvl")), 
    	MetamodelDescriptor.with(Set.of("http://vitruv.tools/methodologisttemplate/uvl")));
  }

  protected RoutinesFacadesProvider createRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    return new mir.routines.uvlToUvlKARaceIng.UvlToUvlKARaceIngRoutinesFacadesProvider(executionState);
  }

  protected void setup() {
    addReaction(new mir.reactions.uvl2uvl.UVLModelInsertedAsRootReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("uvlToUvlKARaceIng.uvl2uvl"))));
    addReaction(new mir.reactions.featureConstraintsToVOCL.FeatureOfConstraintsRemovedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("uvlToUvlKARaceIng.featureConstraintsToVOCL"))));
    addReaction(new mir.reactions.featureConstraintsToVOCL.ConstraintAddedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("uvlToUvlKARaceIng.featureConstraintsToVOCL"))));
    addReaction(new mir.reactions.featureConstraintsToVOCL.ConstraintRemovedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("uvlToUvlKARaceIng.featureConstraintsToVOCL"))));
    addReaction(new mir.reactions.featureConstraintsToVOCL.ConstraintContainerReplacedReaction((executionState) -> createRoutinesFacadesProvider(executionState).getRoutinesFacade(ReactionsImportPath.fromPathString("uvlToUvlKARaceIng.featureConstraintsToVOCL"))));
  }
}
