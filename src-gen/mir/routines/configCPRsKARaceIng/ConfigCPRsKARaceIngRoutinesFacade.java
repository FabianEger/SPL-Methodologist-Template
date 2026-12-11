package mir.routines.configCPRsKARaceIng;

import mir.routines.feature2config.Feature2configRoutinesFacade;
import mir.routines.featureEvolutionToConfig.FeatureEvolutionToConfigRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class ConfigCPRsKARaceIngRoutinesFacade extends AbstractRoutinesFacade {
  public ConfigCPRsKARaceIngRoutinesFacade(final RoutinesFacadesProvider routinesFacadesProvider, final ReactionsImportPath reactionsImportPath) {
    super(routinesFacadesProvider, reactionsImportPath);
    this.feature2config = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("feature2config")));
    this.featureEvolutionToConfig = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureEvolutionToConfig")));
  }

  public final Feature2configRoutinesFacade feature2config;

  public final FeatureEvolutionToConfigRoutinesFacade featureEvolutionToConfig;
}
