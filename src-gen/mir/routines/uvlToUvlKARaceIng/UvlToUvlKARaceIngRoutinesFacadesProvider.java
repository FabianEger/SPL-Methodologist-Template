package mir.routines.uvlToUvlKARaceIng;

import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class UvlToUvlKARaceIngRoutinesFacadesProvider extends AbstractRoutinesFacadesProvider {
  public UvlToUvlKARaceIngRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    super(executionState);
  }

  public AbstractRoutinesFacade createRoutinesFacade(final ReactionsImportPath reactionsImportPath) {
    switch(reactionsImportPath.getPathString()) {
    	case "uvlToUvlKARaceIng": {
    		return new mir.routines.uvlToUvlKARaceIng.UvlToUvlKARaceIngRoutinesFacade(this, reactionsImportPath);
    	}
    	case "uvlToUvlKARaceIng.uvl2uvl": {
    		return new mir.routines.uvl2uvl.Uvl2uvlRoutinesFacade(this, reactionsImportPath);
    	}
    	case "uvlToUvlKARaceIng.featureConstraintsToVOCL": {
    		return new mir.routines.featureConstraintsToVOCL.FeatureConstraintsToVOCLRoutinesFacade(this, reactionsImportPath);
    	}
    	default: {
    		throw new IllegalArgumentException("Unexpected import path: " + reactionsImportPath.getPathString());
    	}
    }
  }
}
