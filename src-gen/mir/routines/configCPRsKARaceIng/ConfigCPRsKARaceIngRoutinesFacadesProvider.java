package mir.routines.configCPRsKARaceIng;

import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.state.ReactionExecutionState;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class ConfigCPRsKARaceIngRoutinesFacadesProvider extends AbstractRoutinesFacadesProvider {
  public ConfigCPRsKARaceIngRoutinesFacadesProvider(final ReactionExecutionState executionState) {
    super(executionState);
  }

  public AbstractRoutinesFacade createRoutinesFacade(final ReactionsImportPath reactionsImportPath) {
    switch(reactionsImportPath.getPathString()) {
    	case "configCPRsKARaceIng": {
    		return new mir.routines.configCPRsKARaceIng.ConfigCPRsKARaceIngRoutinesFacade(this, reactionsImportPath);
    	}
    	case "configCPRsKARaceIng.feature2config": {
    		return new mir.routines.feature2config.Feature2configRoutinesFacade(this, reactionsImportPath);
    	}
    	case "configCPRsKARaceIng.featureEvolutionToConfig": {
    		return new mir.routines.featureEvolutionToConfig.FeatureEvolutionToConfigRoutinesFacade(this, reactionsImportPath);
    	}
    	default: {
    		throw new IllegalArgumentException("Unexpected import path: " + reactionsImportPath.getPathString());
    	}
    }
  }
}
