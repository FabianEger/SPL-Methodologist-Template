package mir.routines.uvlToUvlKARaceIng;

import mir.routines.featureConstraintsToVOCL.FeatureConstraintsToVOCLRoutinesFacade;
import mir.routines.uvl2uvl.Uvl2uvlRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.AbstractRoutinesFacade;
import tools.vitruv.dsls.reactions.runtime.routines.RoutinesFacadesProvider;
import tools.vitruv.dsls.reactions.runtime.structure.ReactionsImportPath;

@SuppressWarnings("all")
public class UvlToUvlKARaceIngRoutinesFacade extends AbstractRoutinesFacade {
  public UvlToUvlKARaceIngRoutinesFacade(final RoutinesFacadesProvider routinesFacadesProvider, final ReactionsImportPath reactionsImportPath) {
    super(routinesFacadesProvider, reactionsImportPath);
    this.uvl2uvl = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("uvl2uvl")));
    this.featureConstraintsToVOCL = this.getRoutinesFacadesProvider().getRoutinesFacade(this.getReactionsImportPath().append(ReactionsImportPath.fromPathString("featureConstraintsToVOCL")));
  }

  public final Uvl2uvlRoutinesFacade uvl2uvl;

  public final FeatureConstraintsToVOCLRoutinesFacade featureConstraintsToVOCL;
}
