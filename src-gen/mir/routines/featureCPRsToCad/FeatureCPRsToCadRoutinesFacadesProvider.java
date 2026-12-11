package mir.routines.featureCPRsToCad;

import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToCadRoutinesFacadesProvider extends AbstractRoutinesFacadesProvider {
  public FeatureCPRsToCadRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    super(executionState);
  }

  public AbstractRoutinesFacade createRoutinesFacade(final ReactionsImportPath reactionsImportPath) {
    switch(reactionsImportPath.getPathString()) {
    	case "featureCPRsToCad": {
    		return new mir.routines.featureCPRsToCad.FeatureCPRsToCadRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToCad.featureToDES": {
    		return new mir.routines.featureToDES.FeatureToDESRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToCad.rootFeatureToDES": {
    		return new mir.routines.rootFeatureToDES.RootFeatureToDESRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToCad.featureToCRASH": {
    		return new mir.routines.featureToCRASH.FeatureToCRASHRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToCad.rootFeatureToCRASH": {
    		return new mir.routines.rootFeatureToCRASH.RootFeatureToCRASHRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToCad.featureToKIN": {
    		return new mir.routines.featureToKIN.FeatureToKINRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToCad.rootFeatureToKIN": {
    		return new mir.routines.rootFeatureToKIN.RootFeatureToKINRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToCad.featureToAERO": {
    		return new mir.routines.featureToAERO.FeatureToAERORoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToCad.rootFeatureToAERO": {
    		return new mir.routines.rootFeatureToAERO.RootFeatureToAERORoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToCad.featureRemovalToCad": {
    		return new mir.routines.featureRemovalToCad.FeatureRemovalToCadRoutinesFacade(this, reactionsImportPath);
    	}
    	default: {
    		throw new IllegalArgumentException("Unexpected import path: " + reactionsImportPath.getPathString());
    	}
    }
  }
}
