package mir.routines.featureCPRsToElectrical;

import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToElectricalRoutinesFacadesProvider extends AbstractRoutinesFacadesProvider {
  public FeatureCPRsToElectricalRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    super(executionState);
  }

  public AbstractRoutinesFacade createRoutinesFacade(final ReactionsImportPath reactionsImportPath) {
    switch(reactionsImportPath.getPathString()) {
    	case "featureCPRsToElectrical": {
    		return new mir.routines.featureCPRsToElectrical.FeatureCPRsToElectricalRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToElectrical.featureToELEC": {
    		return new mir.routines.featureToELEC.FeatureToELECRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToElectrical.rootFeatureToELEC": {
    		return new mir.routines.rootFeatureToELEC.RootFeatureToELECRoutinesFacade(this, reactionsImportPath);
    	}
    	case "featureCPRsToElectrical.featureRemovalToElectrical": {
    		return new mir.routines.featureRemovalToElectrical.FeatureRemovalToElectricalRoutinesFacade(this, reactionsImportPath);
    	}
    	default: {
    		throw new IllegalArgumentException("Unexpected import path: " + reactionsImportPath.getPathString());
    	}
    }
  }
}
