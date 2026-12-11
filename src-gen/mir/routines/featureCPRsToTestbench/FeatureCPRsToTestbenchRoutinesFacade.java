package mir.routines.featureCPRsToTestbench;

import mir.routines.featureRemovalToTestbench.FeatureRemovalToTestbenchRoutinesFacade;
import mir.routines.featureToVAL.FeatureToVALRoutinesFacade;
import mir.routines.rootFeatureToVAL.RootFeatureToVALRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToTestbenchRoutinesFacade extends AbstractRoutinesFacade {
  public FeatureCPRsToTestbenchRoutinesFacade(final RoutinesFacadesProvider routinesFacadesProvider, final ReactionsImportPath reactionsImportPath) {
    super(routinesFacadesProvider, reactionsImportPath);
    this.featureToVAL = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureToVAL")));
    this.rootFeatureToVAL = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("rootFeatureToVAL")));
    this.featureRemovalToTestbench = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureRemovalToTestbench")));
  }

  public final FeatureToVALRoutinesFacade featureToVAL;

  public final RootFeatureToVALRoutinesFacade rootFeatureToVAL;

  public final FeatureRemovalToTestbenchRoutinesFacade featureRemovalToTestbench;
}
