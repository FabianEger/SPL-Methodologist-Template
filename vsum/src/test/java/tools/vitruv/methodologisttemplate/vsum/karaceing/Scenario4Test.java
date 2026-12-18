package tools.vitruv.methodologisttemplate.vsum.karaceing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.eclipse.emf.ecore.util.EcoreUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import UVLPackage.UVLModel;
import tools.vitruv.methodologisttemplate.consistency.karaceing.KARaceIngUtil;
import tools.vitruv.methodologisttemplate.model.bom.BOM;
import tools.vitruv.methodologisttemplate.model.cad.CADDocument;
import tools.vitruv.methodologisttemplate.model.requirements.RequirementsSpecification;
import tools.vitruv.methodologisttemplate.model.thermal.ThermalAnalysisModel;

/**
 * Scenario 4: a feature is removed in the problem space of one domain (concrete instances 4.1-A to
 * 4.4-B). The Feature CPRs for removed features ask what happens with the realising artefacts (delete,
 * keep and re-map to the parent feature, keep without feature); the overlap CPRs propagate deletions to
 * overlapping artefacts and the BOM; the ConfigCPRs mark the feature as deprecated in the configurations that select
 * it (VitruvOCL then reports it with D1 until it is removed from the configuration) and remove it from the others.
 */
public class Scenario4Test extends KARaceIngTestBase {

    @BeforeEach
    void loadInitialState(@TempDir Path storageFolder) {
        // initial state of the product line: the persisted VSUM in src/test/resources/initialstate
        openInitialState(storageFolder);
    }


    private boolean featureExists(String name) {
        return read(List.of(UVLModel.class), view -> KARaceIngUtil.findFeature(root(view, UVLModel.class), name) != null);
    }

    private boolean existsIn(Class<? extends org.eclipse.emf.ecore.EObject> rootType, String rootName, String element) {
        return read(List.of(rootType), view -> find(rootName == null ? root(view, rootType) : root(view, rootType, rootName), element) != null);
    }

    /**
     * 4.1-A Upright mass reduction dropped for the hydrogen car (KIN). kin.UprightMassReduction is removed
     * (its value constraints are not part of the UVL model). The lightweight upright variant is still required for EV cars: it is kept in
     * the KIN CAD model and re-mapped to kin.Suspension. All three cars select the removed feature, so it is deprecated in
     * their configurations.
     */
    @Test
    @DisplayName("4.1-A Upright mass reduction dropped for the hydrogen car (KIN)")
    public void scenario41A() {
        answer("Keep artefact and map it to Suspension", "[FCPR] The feature UprightMassReduction was removed", "in the KIN model")
                .because("Solution-space engineer KIN: the lightweight upright is still needed by the electric cars; only the "
                        + "mass-reduction option for the hydrogen car is dropped, so the part is kept and traced to kin.Suspension.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        // 2026-12-17: answers to the dialogs that no answer of the test covered in the run of 2026-12-17 (runs/after-1)
        answerAlways("Delete artefact", "[FCPR] The feature UprightMassReduction was removed.", " in the PRJ model?").derived()
                .because("Derived from the traces: the requirement ZIE-034 traces only the removed feature UprightMassReduction, so it is deleted.");
        answerAlways("Delete constraint", "[Constraint] The feature UprightMassReduction was removed.").determined()
                .because("Determined: the constraint C062 names the removed feature and has no meaning any more; replacing the feature would change its intent.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> removeFeature(model, "UprightMassReduction"));

        assertFalse(featureExists("UprightMassReduction"));
        assertTrue(existsIn(CADDocument.class, "KIN", "UprightMassReduction"), "lightweight upright kept");
        assertEquals(List.of("Suspension"), featuresOf("kin.cad", "UprightMassReduction"));
        assertRemovedFromConfigurations("UprightMassReduction", "EV3", "CV2", "CV1");
    }

    /**
     * 4.1-B Tank integration into an existing car (DES). des.TankSystemIntegration (and its condition
     * {@code => prj.Conversion}) is removed. The CV1-chassis adapter frame is still needed for CV2 maintenance:
     * it is kept and mapped to des.HydrogenStorageSystem.
     */
    @Test
    @DisplayName("4.1-B Tank integration into an existing car (DES)")
    public void scenario41B() {
        answer("Keep artefact and map it to HydrogenStorageSystem", "[FCPR] The feature TankSystemIntegration was removed", "in the DES model")
                .because("Design Engineer: the adapter frame also carries the H2 storage system of the converted car CV2; deleting "
                        + "it would break CV2, so it is kept and traced to des.HydrogenStorageSystem.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        // 2026-12-17: answers to the dialogs that no answer of the test covered in the run of 2026-12-17 (runs/after-1)
        answerAlways("Delete artefact", "[FCPR] The feature TankSystemIntegration was removed.", " in the PRJ model?").derived()
                .because("Derived from the traces: the requirement ZIE-060 traces only the removed feature TankSystemIntegration, so it is deleted.");
        answerAlways("Delete constraint", "[Constraint] The feature TankSystemIntegration was removed.").determined()
                .because("Determined: the constraint C016 names the removed feature and has no meaning any more; replacing the feature would change its intent.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> removeFeature(model, "TankSystemIntegration"));

        assertTrue(existsIn(CADDocument.class, "DES", "CV1ChassisAdapterFrame"));
        assertTrue(featuresOf("des.cad", "CV1ChassisAdapterFrame").contains("HydrogenStorageSystem"));
        assertRemovedFromConfigurations("TankSystemIntegration", "CV2");
    }

    /**
     * 4.2-A Backfire protection removed (THERMO / DES). thermo.BackfireProtection is removed and its
     * realisation (with the backfire pressure-relief analysis) deleted. The overlap CPR notifies the Design
     * Engineer about the overlapping relief valve and flame arrestor in the intake system (no 1:1 counterpart:
     * kept), who then removes them.
     */
    @Test
    @DisplayName("4.2-A Backfire protection removed (THERMO / DES)")
    public void scenario42A() {
        answerAlways("Delete artefact", "[FCPR] The feature BackfireProtection was removed")
                .because("Thermodynamics Engineer: the backfire analyses exist only for the removed option; keeping them would "
                        + "leave analyses of a function no car has.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Delete constraint", "[Constraint] The feature BackfireProtection was removed.").determined()
                .because("Determined: the constraint C039 names the removed feature and has no meaning any more; replacing the feature would change its intent.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> removeFeature(model, "BackfireProtection"));
        assertNotified("Design Engineer", "BackfireReliefAnalysis", "was removed", "ReliefValveAndFlameArrestor");
        assertTrue(existsIn(CADDocument.class, "DES", "ReliefValveAndFlameArrestor"), "kept until the Design Engineer decides");
        // the Design Engineer removes the relief valve and flame arrestor
        change(List.of(CADDocument.class), view -> EcoreUtil.remove(get(root(view, CADDocument.class, "DES"), "ReliefValveAndFlameArrestor")));

        assertFalse(existsIn(ThermalAnalysisModel.class, null, "BackfireProtection"));
        assertFalse(existsIn(ThermalAnalysisModel.class, null, "BackfireReliefAnalysis"));
        assertFalse(existsIn(CADDocument.class, "DES", "ReliefValveAndFlameArrestor"), "relief valve removed from the intake");
        assertRemovedFromConfigurations("BackfireProtection", "CV2");
    }

    /**
     * 4.2-B Mechanically attached bracing removed (CRASH / DES). crash.MechanicallyAttachedBracing is removed and
     * the lug and sleeve joints are deleted; their BOM items are deleted with them (1:1). The overlap CPR
     * notifies the Design Engineer about the critical bolts of these joints in the DES fastener list, who removes
     * them (their BOM item follows).
     */
    @Test
    @DisplayName("4.2-B Mechanically attached bracing removed (CRASH / DES)")
    public void scenario42B() {
        answerAlways("Delete artefact", "[FCPR] The feature MechanicallyAttachedBracing was removed")
                .because("Crash Structure Engineer: the bolted bracing is replaced by the bonded one; its parts have no use in "
                        + "any car of the line.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Delete constraint", "[Constraint] The feature MechanicallyAttachedBracing was removed.").determined()
                .because("Determined: the constraint C023 names the removed feature and has no meaning any more; replacing the feature would change its intent.");
        answerAlways("Keep feature", "[FCPR] The feature Fasteners has no realisation in the bom model any more.").derived()
                .because("Derived from the configurations and traces: a car selects Fasteners or a requirement traces it, so it is kept.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> removeFeature(model, "MechanicallyAttachedBracing"));
        assertNotified("Design Engineer", "MechanicallyAttachedBracing", "CriticalBracingBolts");
        // the Design Engineer removes the critical bolts of the removed joints
        change(List.of(CADDocument.class), view -> EcoreUtil.remove(get(root(view, CADDocument.class, "DES"), "CriticalBracingBolts")));

        assertFalse(existsIn(CADDocument.class, "CRASH", "LugJoints"));
        assertFalse(existsIn(CADDocument.class, "DES", "CriticalBracingBolts"), "critical bolts removed from the fasteners");
        assertFalse(existsIn(BOM.class, null, "DES-CriticalBracingBolts"));
        assertFalse(existsIn(BOM.class, null, "CRASH-LugJoints"));
        assertRemovedFromConfigurations("MechanicallyAttachedBracing", "CV1");
    }

    /**
     * 4.3-A Engine conversion to hydrogen (THERMO / DES). thermo.EngineConversionToHydrogen is removed and the
     * conversion analysis deleted; the overlap CPR notifies the Design Engineer, who removes the conversion
     * parts (adapted cylinder head, injector adapters) from the engine CAD; their BOM items are deleted with them
     * (1:1); the CV1-chassis adapter is kept.
     * des.CombustionEngine keeps its realisation.
     */
    @Test
    @DisplayName("4.3-A Engine conversion to hydrogen (THERMO / DES)")
    public void scenario43A() {
        answerAlways("Delete artefact", "[FCPR] The feature EngineConversionToHydrogen was removed")
                .because("Thermodynamics Engineer: the conversion analyses only describe the dropped conversion; they are deleted "
                        + "with it.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Delete constraint", "[Constraint] The feature EngineConversionToHydrogen was removed.").determined()
                .because("Determined: the constraint C038 names the removed feature and has no meaning any more; replacing the feature would change its intent.");
        answerAlways("Keep feature", "[FCPR] The feature CombustionEngine has no realisation in the bom model any more.").derived()
                .because("Derived from the configurations and traces: a car selects CombustionEngine or a requirement traces it, so it is kept.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> removeFeature(model, "EngineConversionToHydrogen"));
        assertNotified("Design Engineer", "EngineConversionAnalysis", "was removed", "HydrogenConversionParts");
        // the Design Engineer removes the conversion parts
        change(List.of(CADDocument.class), view -> EcoreUtil.remove(get(root(view, CADDocument.class, "DES"), "HydrogenConversionParts")));

        assertFalse(existsIn(CADDocument.class, "DES", "HydrogenConversionParts"));
        assertFalse(existsIn(BOM.class, null, "DES-AdaptedCylinderHead"));
        assertTrue(existsIn(CADDocument.class, "DES", "CV1ChassisAdapterFrame"), "adapter frame kept");
        assertEquals(List.of("CombustionEngine"), artefactsOf("CombustionEngine", "des.cad"));
        assertRemovedFromConfigurations("EngineConversionToHydrogen", "CV2");
    }

    /**
     * 4.4-A Conversion development type removed (PRJ / DES). prj.DevelopmentType (with NewDevelopment and
     * Conversion) is removed and its sections in the requirements specification are deleted. DES then
     * removes the CV1-chassis adapter; since des.TankSystemIntegration has no other realisation, the reverse
     * Feature CPR removes the feature. Both features are deprecated in the configuration of CV2 (which selects them).
     */
    @Test
    @DisplayName("4.4-A Conversion development type removed (PRJ / DES)")
    public void scenario44A() {
        answerAlways("Delete artefact", "[FCPR] The feature DevelopmentType was removed")
                .because("Project Manager: the sections on the development type describe a decision the product line no longer "
                        + "offers.");
        // PS 2 (DES): the DES feature has no other realisation after the DES change (step 4)
        answer("Remove feature", "[FCPR] The feature TankSystemIntegration has no realisation")
                .because("Variability Engineer DES: without the conversion development type no car integrates a tank into an "
                        + "existing chassis; the feature has no realisation left and no future use, so it is removed (CV2, which "
                        + "selects it, gets it as deprecated).");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Delete constraint", "[Constraint] The feature DevelopmentType was removed.").determined()
                .because("Determined: the constraint C016 names the removed feature and has no meaning any more; replacing the feature would change its intent.");
        answerAlways("Delete artefact", "[FCPR] The feature TankSystemIntegration was removed.").derived()
                .because("Derived from the traces: the requirement ZIE-060 traces only the removed feature TankSystemIntegration, so it is deleted.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> removeFeature(model, "DevelopmentType"));
        change(List.of(CADDocument.class), view -> EcoreUtil.remove(get(root(view, CADDocument.class, "DES"), "CV1ChassisAdapterFrame")));

        assertFalse(featureExists("Conversion"));
        assertFalse(featureExists("TankSystemIntegration"));
        assertFalse(existsIn(RequirementsSpecification.class, null, "DevelopmentType"));
        assertRemovedFromConfigurations("DevelopmentType", "EV3", "CV2", "CV1");
        assertRemovedFromConfigurations("NewDevelopment", "EV3", "CV1");
        assertRemovedFromConfigurations("Conversion", "CV2");
        assertRemovedFromConfigurations("TankSystemIntegration", "CV2");
    }

    /**
     * 4.4-B Retiring the FS2019 rule set (PRJ / CRASH). prj.FS2019 is removed with its rule baseline; CRASH
     * deletes the 2019 harness brackets and bracing joints and removes HarnessBracketDesign,
     * LapBeltSeatOpening and MechanicallyAttachedBracing. The features are deprecated in the configuration of
     * CV1 (an FS2019 car, the only one that selects them) and removed from the others.
     */
    @Test
    @DisplayName("4.4-B Retiring the FS2019 rule set (PRJ / CRASH)")
    public void scenario44B() {
        answerAlways("Delete artefact", "[FCPR] The feature FS2019 was removed")
                .because("Project Manager: the FS2019 rules are retired; their sections are no longer valid requirements.");
        answerAlways("Delete artefact", "[FCPR] The feature", "was removed", "in the CRASH model")
                .because("Crash Structure Engineer: the 2019 harness brackets and bracing joints are only needed for the retired rule "
                        + "set.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        // 2026-12-17: answers to the dialogs that no answer of the test covered in the run of 2026-12-17 (runs/after-1)
        answerAlways("Delete artefact", "[FCPR] The feature", "was removed", " in the PRJ model?").derived()
                .because("Derived from the traces: the requirements of HarnessBracketDesign, LapBeltSeatOpening and MechanicallyAttachedBracing "
                        + "(ANF-076 to ANF-087, ANF-174 to ANF-178, ANF-184) trace only the removed feature, so they are deleted.");
        answerAlways("Delete constraint", "[Constraint] The feature FS2019 was removed.").determined()
                .because("Determined: the constraint C018 names the removed feature and has no meaning any more; replacing the feature would change its intent.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> removeFeature(model, "FS2019"));
        changeFeatureModel(model -> {
            removeFeature(model, "HarnessBracketDesign");
            removeFeature(model, "LapBeltSeatOpening");
            removeFeature(model, "MechanicallyAttachedBracing");
        });

        assertFalse(existsIn(RequirementsSpecification.class, null, "FS2019"));
        assertFalse(existsIn(CADDocument.class, "CRASH", "HarnessBracketDesign"));
        assertFalse(existsIn(CADDocument.class, "CRASH", "MechanicallyAttachedBracing"));
        assertRemovedFromConfigurations("FS2019", "CV1");
        assertRemovedFromConfigurations("HarnessBracketDesign", "CV1");
        assertNotNull(configFeature(readConfiguration("EV3"), "FS2025"));
    }
}
