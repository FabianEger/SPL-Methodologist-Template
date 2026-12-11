package mir.routines.featureCPRsToThermal;

import mir.routines.featureRemovalToThermal.FeatureRemovalToThermalRoutinesFacade;
import mir.routines.featureToTHERMO.FeatureToTHERMORoutinesFacade;
import mir.routines.rootFeatureToTHERMO.RootFeatureToTHERMORoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToThermalRoutinesFacade extends AbstractRoutinesFacade {
  public FeatureCPRsToThermalRoutinesFacade(final RoutinesFacadesProvider routinesFacadesProvider, final ReactionsImportPath reactionsImportPath) {
    super(routinesFacadesProvider, reactionsImportPath);
    this.featureToTHERMO = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureToTHERMO")));
    this.rootFeatureToTHERMO = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("rootFeatureToTHERMO")));
    this.featureRemovalToThermal = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureRemovalToThermal")));
  }

  public final FeatureToTHERMORoutinesFacade featureToTHERMO;

  public final RootFeatureToTHERMORoutinesFacade rootFeatureToTHERMO;

  public final FeatureRemovalToThermalRoutinesFacade featureRemovalToThermal;
}
