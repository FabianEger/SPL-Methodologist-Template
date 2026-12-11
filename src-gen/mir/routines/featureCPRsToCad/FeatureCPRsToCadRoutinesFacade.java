package mir.routines.featureCPRsToCad;

import mir.routines.featureRemovalToCad.FeatureRemovalToCadRoutinesFacade;
import mir.routines.featureToAERO.FeatureToAERORoutinesFacade;
import mir.routines.featureToCRASH.FeatureToCRASHRoutinesFacade;
import mir.routines.featureToDES.FeatureToDESRoutinesFacade;
import mir.routines.featureToKIN.FeatureToKINRoutinesFacade;
import mir.routines.rootFeatureToAERO.RootFeatureToAERORoutinesFacade;
import mir.routines.rootFeatureToCRASH.RootFeatureToCRASHRoutinesFacade;
import mir.routines.rootFeatureToDES.RootFeatureToDESRoutinesFacade;
import mir.routines.rootFeatureToKIN.RootFeatureToKINRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class FeatureCPRsToCadRoutinesFacade extends AbstractRoutinesFacade {
  public FeatureCPRsToCadRoutinesFacade(final RoutinesFacadesProvider routinesFacadesProvider, final ReactionsImportPath reactionsImportPath) {
    super(routinesFacadesProvider, reactionsImportPath);
    this.featureToDES = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureToDES")));
    this.rootFeatureToDES = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("rootFeatureToDES")));
    this.featureToCRASH = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureToCRASH")));
    this.rootFeatureToCRASH = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("rootFeatureToCRASH")));
    this.featureToKIN = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureToKIN")));
    this.rootFeatureToKIN = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("rootFeatureToKIN")));
    this.featureToAERO = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureToAERO")));
    this.rootFeatureToAERO = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("rootFeatureToAERO")));
    this.featureRemovalToCad = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureRemovalToCad")));
  }

  public final FeatureToDESRoutinesFacade featureToDES;

  public final RootFeatureToDESRoutinesFacade rootFeatureToDES;

  public final FeatureToCRASHRoutinesFacade featureToCRASH;

  public final RootFeatureToCRASHRoutinesFacade rootFeatureToCRASH;

  public final FeatureToKINRoutinesFacade featureToKIN;

  public final RootFeatureToKINRoutinesFacade rootFeatureToKIN;

  public final FeatureToAERORoutinesFacade featureToAERO;

  public final RootFeatureToAERORoutinesFacade rootFeatureToAERO;

  public final FeatureRemovalToCadRoutinesFacade featureRemovalToCad;
}
