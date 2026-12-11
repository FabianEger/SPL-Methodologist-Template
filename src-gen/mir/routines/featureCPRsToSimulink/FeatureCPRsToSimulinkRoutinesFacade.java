package mir.routines.featureCPRsToSimulink;

import mir.routines.featureRemovalToSimulink.FeatureRemovalToSimulinkRoutinesFacade;
import mir.routines.featureToSIM.FeatureToSIMRoutinesFacade;
import mir.routines.rootFeatureToSIM.RootFeatureToSIMRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToSimulinkRoutinesFacade extends AbstractRoutinesFacade {
  public FeatureCPRsToSimulinkRoutinesFacade(final RoutinesFacadesProvider routinesFacadesProvider, final ReactionsImportPath reactionsImportPath) {
    super(routinesFacadesProvider, reactionsImportPath);
    this.featureToSIM = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureToSIM")));
    this.rootFeatureToSIM = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("rootFeatureToSIM")));
    this.featureRemovalToSimulink = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureRemovalToSimulink")));
  }

  public final FeatureToSIMRoutinesFacade featureToSIM;

  public final RootFeatureToSIMRoutinesFacade rootFeatureToSIM;

  public final FeatureRemovalToSimulinkRoutinesFacade featureRemovalToSimulink;
}
