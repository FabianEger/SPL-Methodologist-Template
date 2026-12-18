package tools.vitruv.methodologisttemplate.vsum.karaceing;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import UVLPackage.UVLModel;
import tools.vitruv.methodologisttemplate.consistency.UVLConstraintsToVitruvOCL;

/**
 * Constraint CPR for a removed feature (FeatureConstraintsToVOCL.reactions): the Variability Engineer decides what
 * happens with a constraint that names the removed feature. thermo.BackfireProtection (parent CombustionProcess) is
 * named by C039 (BackfireProtection <=> Hydrogen & Combustion).
 */
public class ConstraintOfRemovedFeatureTest extends KARaceIngTestBase {

    private static final String DIALOG = "[Constraint] The feature BackfireProtection was removed";

    @BeforeEach
    void loadInitialState(@TempDir Path storageFolder) {
        openInitialState(storageFolder);
    }

    /** The formula of the constraint in the UVL model of the VSUM, or null if it does not exist. */
    private String constraintInModel(String name) {
        return read(List.of(UVLModel.class), view -> root(view, UVLModel.class).getConstraints().getConstraint().stream()
                .filter(c -> name.equals(UVLConstraintsToVitruvOCL.nameOf(c))).findFirst()
                .map(UVLConstraintsToVitruvOCL::describe).orElse(null));
    }

    @Test
    @DisplayName("Delete the constraint")
    public void deleteConstraint() {
        assertNotNull(constraintStore.invariant("C039"), "C039 in the initial state");
        answer("Delete constraint", DIALOG, "C039");
        // 2026-12-17: answers to the dialogs that no answer of the test covered in the run of 2026-12-17 (runs/after-1)
        answerAlways("Delete artefact", "[FCPR] The feature BackfireProtection was removed.", " in the PRJ model?").derived()
                .because("Derived from the traces: the requirements ANF-982 to ANF-986, FUN-119 and FUN-120 trace only the removed feature BackfireProtection, so they are deleted.");
        answerAlways("Keep artefact and map it to CombustionProcess", "[FCPR] The feature BackfireProtection was removed.", " in the THERMO model?").decision()
                .because("Decision: the thermal artefacts BackfireProtection and BackfireReliefAnalysis realise only the removed feature, but they are work of the THERMO engineer, who decides on deleting them; until then they stay, mapped to the parent feature.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> removeFeature(model, "BackfireProtection"));

        assertNull(constraintInModel("C039"), "C039 deleted from the UVL model");
        assertNull(constraintStore.invariant("C039"), "invariant C039 deleted from the constraint store");
        assertNotified("Variability Engineer", "BackfireProtection was removed", "deleted C039");
    }

    @Test
    @DisplayName("Replace the removed feature by its parent feature")
    public void replaceByParentFeature() {
        answer("Replace by the parent feature CombustionProcess", DIALOG, "C039");
        // 2026-12-17: answers to the dialogs that no answer of the test covered in the run of 2026-12-17 (runs/after-1)
        answerAlways("Delete artefact", "[FCPR] The feature BackfireProtection was removed.", " in the PRJ model?").derived()
                .because("Derived from the traces: the requirements ANF-982 to ANF-986, FUN-119 and FUN-120 trace only the removed feature BackfireProtection, so they are deleted.");
        answerAlways("Keep artefact and map it to CombustionProcess", "[FCPR] The feature BackfireProtection was removed.", " in the THERMO model?").decision()
                .because("Decision: the thermal artefacts BackfireProtection and BackfireReliefAnalysis realise only the removed feature, but they are work of the THERMO engineer, who decides on deleting them; until then they stay, mapped to the parent feature.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> removeFeature(model, "BackfireProtection"));

        String c039 = constraintInModel("C039");
        assertNotNull(c039, "C039 kept");
        assertTrue(c039.startsWith("C039 (CombustionProcess <=> "), c039);
        String invariant = constraintStore.invariant("C039");
        assertNotNull(invariant, "invariant C039 generated again");
        assertTrue(invariant.contains("f.name == \"CombustionProcess\""), invariant);
        assertTrue(!invariant.contains("BackfireProtection"), invariant);
        assertNotified("Variability Engineer", "BackfireProtection was removed", "changed C039", "is now C039 (CombustionProcess <=> ");
    }

    @Test
    @DisplayName("Replace the removed feature by another feature")
    public void replaceByAnotherFeature() {
        answer("Replace by another feature", DIALOG, "C039");
        answer("HydrogenCombustion", "[Constraint] Which feature should replace BackfireProtection in C039?");
        // 2026-12-17: answers to the dialogs that no answer of the test covered in the run of 2026-12-17 (runs/after-1)
        answerAlways("Delete artefact", "[FCPR] The feature BackfireProtection was removed.", " in the PRJ model?").derived()
                .because("Derived from the traces: the requirements ANF-982 to ANF-986, FUN-119 and FUN-120 trace only the removed feature BackfireProtection, so they are deleted.");
        answerAlways("Keep artefact and map it to CombustionProcess", "[FCPR] The feature BackfireProtection was removed.", " in the THERMO model?").decision()
                .because("Decision: the thermal artefacts BackfireProtection and BackfireReliefAnalysis realise only the removed feature, but they are work of the THERMO engineer, who decides on deleting them; until then they stay, mapped to the parent feature.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> removeFeature(model, "BackfireProtection"));

        String c039 = constraintInModel("C039");
        assertNotNull(c039, "C039 kept");
        assertTrue(c039.startsWith("C039 (HydrogenCombustion <=> "), c039);
        String invariant = constraintStore.invariant("C039");
        assertNotNull(invariant, "invariant C039 generated again");
        assertTrue(invariant.contains("f.name == \"HydrogenCombustion\""), invariant);
        assertNotified("Variability Engineer", "changed C039", "is now C039 (HydrogenCombustion <=> ");
    }
}
