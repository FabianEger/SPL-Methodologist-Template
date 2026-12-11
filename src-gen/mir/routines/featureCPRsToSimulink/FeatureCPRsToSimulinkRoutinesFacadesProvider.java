package mir.routines.featureCPRsToSimulink;

import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToSimulinkRoutinesFacadesProvider extends AbstractRoutinesFacadesProvider {
  public FeatureCPRsToSimulinkRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    super(executionState);
  }

  public AbstractRoutinesFacade createRoutinesFacade(final ReactionsImportPath reactionsImportPath) {
    switch(reactionsImportPath.getPathString()) {
    	case "featureCPRsToSimulink": {
    		return new mir.routines.featureCPRsToSimulink.FeatureCPRsToSimulinkRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToSimulink.featureToSIM": {
    		return new mir.routines.featureToSIM.FeatureToSIMRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToSimulink.rootFeatureToSIM": {
    		return new mir.routines.rootFeatureToSIM.RootFeatureToSIMRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToSimulink.featureRemovalToSimulink": {
    		return new mir.routines.featureRemovalToSimulink.FeatureRemovalToSimulinkRoutinesFacade(this, reactionsImportPath);
    	}
    	default: {
    		throw new IllegalArgumentException("Unexpected import path: " + reactionsImportPath.getPathString());
    	}
    }
  }
}
