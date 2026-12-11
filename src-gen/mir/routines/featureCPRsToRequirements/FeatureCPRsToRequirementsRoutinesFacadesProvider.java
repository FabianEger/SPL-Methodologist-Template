package mir.routines.featureCPRsToRequirements;

import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToRequirementsRoutinesFacadesProvider extends AbstractRoutinesFacadesProvider {
  public FeatureCPRsToRequirementsRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    super(executionState);
  }

  public AbstractRoutinesFacade createRoutinesFacade(final ReactionsImportPath reactionsImportPath) {
    switch(reactionsImportPath.getPathString()) {
    	case "featureCPRsToRequirements": {
    		return new mir.routines.featureCPRsToRequirements.FeatureCPRsToRequirementsRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToRequirements.featureToPRJ": {
    		return new mir.routines.featureToPRJ.FeatureToPRJRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToRequirements.rootFeatureToPRJ": {
    		return new mir.routines.rootFeatureToPRJ.RootFeatureToPRJRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToRequirements.featureRemovalToRequirements": {
    		return new mir.routines.featureRemovalToRequirements.FeatureRemovalToRequirementsRoutinesFacade(this, reactionsImportPath);
    	}
    	default: {
    		throw new IllegalArgumentException("Unexpected import path: " + reactionsImportPath.getPathString());
    	}
    }
  }
}
