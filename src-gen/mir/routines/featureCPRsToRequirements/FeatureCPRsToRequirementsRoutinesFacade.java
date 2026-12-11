package mir.routines.featureCPRsToRequirements;

import mir.routines.featureRemovalToRequirements.FeatureRemovalToRequirementsRoutinesFacade;
import mir.routines.featureToPRJ.FeatureToPRJRoutinesFacade;
import mir.routines.rootFeatureToPRJ.RootFeatureToPRJRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToRequirementsRoutinesFacade extends AbstractRoutinesFacade {
  public FeatureCPRsToRequirementsRoutinesFacade(final RoutinesFacadesProvider routinesFacadesProvider, final ReactionsImportPath reactionsImportPath) {
    super(routinesFacadesProvider, reactionsImportPath);
    this.featureToPRJ = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureToPRJ")));
    this.rootFeatureToPRJ = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("rootFeatureToPRJ")));
    this.featureRemovalToRequirements = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureRemovalToRequirements")));
  }

  public final FeatureToPRJRoutinesFacade featureToPRJ;

  public final RootFeatureToPRJRoutinesFacade rootFeatureToPRJ;

  public final FeatureRemovalToRequirementsRoutinesFacade featureRemovalToRequirements;
}
