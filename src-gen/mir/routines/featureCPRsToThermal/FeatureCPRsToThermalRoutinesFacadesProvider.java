package mir.routines.featureCPRsToThermal;

import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToThermalRoutinesFacadesProvider extends AbstractRoutinesFacadesProvider {
  public FeatureCPRsToThermalRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    super(executionState);
  }

  public AbstractRoutinesFacade createRoutinesFacade(final ReactionsImportPath reactionsImportPath) {
    switch(reactionsImportPath.getPathString()) {
    	case "featureCPRsToThermal": {
    		return new mir.routines.featureCPRsToThermal.FeatureCPRsToThermalRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToThermal.featureToTHERMO": {
    		return new mir.routines.featureToTHERMO.FeatureToTHERMORoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToThermal.rootFeatureToTHERMO": {
    		return new mir.routines.rootFeatureToTHERMO.RootFeatureToTHERMORoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToThermal.featureRemovalToThermal": {
    		return new mir.routines.featureRemovalToThermal.FeatureRemovalToThermalRoutinesFacade(this, reactionsImportPath);
    	}
    	default: {
    		throw new IllegalArgumentException("Unexpected import path: " + reactionsImportPath.getPathString());
    	}
    }
  }
}
