package mir.routines.featureCPRsToTestbench;

import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToTestbenchRoutinesFacadesProvider extends AbstractRoutinesFacadesProvider {
  public FeatureCPRsToTestbenchRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    super(executionState);
  }

  public AbstractRoutinesFacade createRoutinesFacade(final ReactionsImportPath reactionsImportPath) {
    switch(reactionsImportPath.getPathString()) {
    	case "featureCPRsToTestbench": {
    		return new mir.routines.featureCPRsToTestbench.FeatureCPRsToTestbenchRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToTestbench.featureToVAL": {
    		return new mir.routines.featureToVAL.FeatureToVALRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToTestbench.rootFeatureToVAL": {
    		return new mir.routines.rootFeatureToVAL.RootFeatureToVALRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToTestbench.featureRemovalToTestbench": {
    		return new mir.routines.featureRemovalToTestbench.FeatureRemovalToTestbenchRoutinesFacade(this, reactionsImportPath);
    	}
    	default: {
    		throw new IllegalArgumentException("Unexpected import path: " + reactionsImportPath.getPathString());
    	}
    }
  }
}
