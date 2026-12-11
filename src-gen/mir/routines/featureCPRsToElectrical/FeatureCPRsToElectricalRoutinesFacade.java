package mir.routines.featureCPRsToElectrical;

import mir.routines.featureRemovalToElectrical.FeatureRemovalToElectricalRoutinesFacade;
import mir.routines.featureToELEC.FeatureToELECRoutinesFacade;
import mir.routines.rootFeatureToELEC.RootFeatureToELECRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToElectricalRoutinesFacade extends AbstractRoutinesFacade {
  public FeatureCPRsToElectricalRoutinesFacade(final RoutinesFacadesProvider routinesFacadesProvider, final ReactionsImportPath reactionsImportPath) {
    super(routinesFacadesProvider, reactionsImportPath);
    this.featureToELEC = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureToELEC")));
    this.rootFeatureToELEC = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("rootFeatureToELEC")));
    this.featureRemovalToElectrical = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureRemovalToElectrical")));
  }

  public final FeatureToELECRoutinesFacade featureToELEC;

  public final RootFeatureToELECRoutinesFacade rootFeatureToELEC;

  public final FeatureRemovalToElectricalRoutinesFacade featureRemovalToElectrical;
}
