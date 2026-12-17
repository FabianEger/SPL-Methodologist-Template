package tools.vitruv.methodologisttemplate.vsum.karaceing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import UVLPackage.UVLModel;
import tools.vitruv.methodologisttemplate.consistency.karaceing.KARaceIngUtil;
import tools.vitruv.methodologisttemplate.model.bom.BOM;
import tools.vitruv.methodologisttemplate.model.cad.CADDocument;
import tools.vitruv.methodologisttemplate.model.electrical.ElectricalDesign;
import tools.vitruv.methodologisttemplate.model.simulink.SimulinkModel;
import tools.vitruv.methodologisttemplate.model.testbench.TestBenchConfiguration;
import tools.vitruv.methodologisttemplate.model.thermal.ThermalAnalysisModel;

/**
 * Scenario 6: a solution-space artefact is removed from one domain (concrete instances 6.1-A to 6.4-A).
 * The reverse Feature CPRs remove the trace links of the removed artefact and ask whether a feature
 * without any remaining realisation is removed; the overlap CPRs ask whether overlapping artefacts of
 * other domains (and BOM items) are removed as well; requirement traces are cleaned up.
 */
public class Scenario6Test extends KARaceIngTestBase {

    @BeforeEach
    void loadInitialState(@TempDir Path storageFolder) {
        // initial state of the product line: the persisted VSUM in src/test/resources/initialstate
        openInitialState(storageFolder);
    }


    /** Removes the element with the given name from the first root of the given type (or the root with the given name). */
    private void removeElement(Class<? extends EObject> rootType, String rootName, String element) {
        change(List.of(rootType), view -> {
            EObject root = rootName == null ? root(view, rootType) : root(view, rootType, rootName);
            EcoreUtil.remove(get(root, element));
        });
    }

    private boolean existsIn(Class<? extends EObject> rootType, String rootName, String element) {
        return read(List.of(rootType), view -> find(rootName == null ? root(view, rootType) : root(view, rootType, rootName), element) != null);
    }

    /**
     * 6.1-A Lidar bracket on the main hoop (CRASH / SIM). CRASH removes the lidar bracket. The trace link to
     * crash.MainHoop is removed (MainHoop keeps its other realisation, so the problem space is unchanged);
     * the BOM item is deleted (1:1); the Simulation Engineer is notified about the perception pose, which she
     * removes.
     */
    @Test
    @DisplayName("6.1-A Lidar bracket on the main hoop (CRASH / SIM)")
    public void scenario61A() {
        answerRemainingDialogsWithDefaults();

        removeElement(CADDocument.class, "CRASH", "LidarBracket");
        assertNotified("Simulation Engineer", "LidarBracket was removed", "LidarPoseMainHoop");
        removeElement(SimulinkModel.class, null, "LidarPoseMainHoop");

        assertFalse(artefactsOf("MainHoop", "crash.cad").contains("LidarBracket"), "dangling feature link removed");
        assertTrue(artefactsOf("MainHoop", "crash.cad").contains("MainHoop"));
        assertFalse(existsIn(SimulinkModel.class, null, "LidarPoseMainHoop"));
        assertFalse(existsIn(BOM.class, null, "CRASH-LidarBracket"));
    }

    /**
     * 6.1-B Over-pressure relays of the H2 shutdown circuit (ELEC / DES). ELEC removes the over-pressure relay
     * chain from elec.SDCHydrogen. The overlap CPR notifies the Design Engineer about the relay contacts of the
     * pressure regulator, who removes them (to be replaced by a normally-closed switch); their BOM item follows.
     */
    @Test
    @DisplayName("6.1-B Over-pressure relays of the H2 shutdown circuit (ELEC / DES)")
    public void scenario61B() {
        answerRemainingDialogsWithDefaults();

        removeElement(ElectricalDesign.class, null, "OverPressureRelayChain");
        assertNotified("Design Engineer", "OverPressureRelayChain", "was removed", "RelayContacts");
        removeElement(CADDocument.class, "DES", "RelayContacts");

        assertFalse(existsIn(CADDocument.class, "DES", "RelayContacts"));
        assertFalse(existsIn(BOM.class, null, "DES-RelayContacts"));
        assertFalse(artefactsOf("SDCHydrogen", "elec.electrical").contains("OverPressureRelayChain"));
        assertTrue(artefactsOf("SDCHydrogen", "elec.electrical").contains("SDCHydrogen"));
    }

    /**
     * 6.1-C ROS1 nodes (SIM / ELEC). SIM deletes the ROS1 nodes of sim.ASStateMachine and sim.StatusIndication.
     * The overlap CPR notifies the Electrical Engineer about the obsolete ROS1 bridge port of the CarPC, which
     * she removes from the electrical design.
     */
    @Test
    @DisplayName("6.1-C ROS1 nodes (SIM / ELEC)")
    public void scenario61C() {
        answerRemainingDialogsWithDefaults();

        change(List.of(SimulinkModel.class), view -> {
            SimulinkModel model = root(view, SimulinkModel.class);
            EcoreUtil.remove(get(model, "ROS1StateMachineNode"));
            EcoreUtil.remove(get(model, "ROS1StatusNode"));
        });
        assertNotified("Electrical Engineer", "ROS1StateMachineNode", "was removed", "ROS1BridgePort");
        removeElement(ElectricalDesign.class, null, "ROS1BridgePort");

        assertFalse(existsIn(ElectricalDesign.class, null, "ROS1BridgePort"));
        assertTrue(existsIn(ElectricalDesign.class, null, "CarPC"));
    }

    /**
     * 6.1-D TS-connector check (ELEC / SIM). ELEC removes the plug-detection circuit from elec.TSWiring. The
     * TS activation logic in SIM still waits for the plug-detection signal: the overlap CPR notifies the
     * Simulation Engineer, who removes it.
     */
    @Test
    @DisplayName("6.1-D TS-connector check (ELEC / SIM)")
    public void scenario61D() {
        answerRemainingDialogsWithDefaults();

        removeElement(ElectricalDesign.class, null, "PlugDetectionCircuit");
        assertNotified("Simulation Engineer", "PlugDetectionCircuit", "was removed", "PlugDetectionSignal");
        removeElement(SimulinkModel.class, null, "PlugDetectionSignal");

        assertFalse(existsIn(SimulinkModel.class, null, "PlugDetectionSignal"));
        assertFalse(artefactsOf("TSWiring", "elec.electrical").contains("PlugDetectionCircuit"));
        assertTrue(artefactsOf("TSWiring", "elec.electrical").contains("TSWiring"));
    }

    /**
     * 6.2-A VDC Simulink model replaced by C++ (SIM / KIN). SIM deletes the Simulink model of
     * sim.VehicleDynamicsControl; KIN moves the vehicle parameters (kinematics tables) to the C++ parameter
     * file: the overlap CPR notifies the Kinematics Engineer, who deletes the overlapping sketch. The kinematics
     * tables were the only realisation of
     * kin.KinematicsForTyreModel: the reverse Feature CPR asks, and the feature is removed (also from EV3, CV1).
     */
    @Test
    @DisplayName("6.2-A VDC Simulink model replaced by C++ (SIM / KIN)")
    public void scenario62A() {
        // PS 2 (KIN): the KIN feature has no realisation left after the KIN change (step 3b)
        answer("Remove feature", "[FCPR] The feature KinematicsForTyreModel has no realisation")
                .because("Variability Engineer KIN: the kinematics tables existed only to feed the Simulink tyre model; the C++ "
                        + "controller reads its parameters from its own file, so the option has no purpose any more (EV3 and CV1, "
                        + "which select it, get it as deprecated).");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Delete artefact", "[FCPR] The feature KinematicsForTyreModel was removed.").derived()
                .because("Derived from the traces: the requirement ZIE-033 traces only the removed feature KinematicsForTyreModel, so it is deleted.");
        answerRemainingDialogsWithDefaults();

        change(List.of(SimulinkModel.class), view -> {
            SimulinkModel model = root(view, SimulinkModel.class);
            EcoreUtil.remove(get(model, "VDCSimulinkModel"));
            EcoreUtil.remove(get(model, "VDCParameterSet"));
        });
        assertNotified("Kinematics Engineer", "VDCParameterSet", "was removed", "KinematicsTables");
        removeElement(CADDocument.class, "KIN", "KinematicsTables");

        assertFalse(existsIn(CADDocument.class, "KIN", "KinematicsTables"));
        boolean featureStillExists = read(List.of(UVLModel.class),
                view -> KARaceIngUtil.findFeature(root(view, UVLModel.class), "KinematicsForTyreModel") != null);
        assertFalse(featureStillExists);
        assertRemovedFromConfigurations("KinematicsForTyreModel", "EV3", "CV1");
    }

    /**
     * 6.2-B Old inverter after the XPulse change (ELEC / SIM). ELEC removes the old inverter. The overlap CPRs
     * remove the old inverter interface blocks of the power limitation and the regeneration in SIM and the
     * BOM item (1:1, no dialog); sim.PowerLimitation and sim.Regeneration keep their realisation.
     */
    @Test
    @DisplayName("6.2-B Old inverter after the XPulse change (ELEC / SIM)")
    public void scenario62B() {
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Keep feature", "[FCPR] The feature HighVoltage has no realisation in the bom model any more.").derived()
                .because("Derived from the configurations and traces: a car selects HighVoltage or a requirement traces it, so it is kept.");
        answerRemainingDialogsWithDefaults();

        removeElement(ElectricalDesign.class, null, "OldInverter");

        assertFalse(existsIn(SimulinkModel.class, null, "OldInverterInterface"));
        assertFalse(existsIn(SimulinkModel.class, null, "OldInverterRegenInterface"));
        assertFalse(existsIn(BOM.class, null, "ELEC-OldInverter"));
        assertFalse(artefactsOf("PowerLimitation", "sim.simulink").contains("OldInverterInterface"));
        assertTrue(artefactsOf("PowerLimitation", "sim.simulink").contains("PowerLimitation"));
    }

    /**
     * 6.2-C BSPD inspection test (VAL / ELEC). VAL removes the BSPD signal-injection test; ELEC removes the
     * test-signal connector of the BSPD after the overlap CPR notified the Electrical Engineer. The trace link from
     * elec.BrakeSystemPlausibilityDevice to the connector is removed; the feature keeps its circuit.
     */
    @Test
    @DisplayName("6.2-C BSPD inspection test (VAL / ELEC)")
    public void scenario62C() {
        answerRemainingDialogsWithDefaults();

        removeElement(TestBenchConfiguration.class, null, "BSPDSignalInjectionTest");
        assertNotified("Electrical Engineer", "BSPDSignalInjectionTest", "was removed", "BSPDTestConnector");
        removeElement(ElectricalDesign.class, null, "BSPDTestConnector");

        assertFalse(existsIn(ElectricalDesign.class, null, "BSPDTestConnector"));
        assertEquals(List.of("BrakeSystemPlausibilityDevice"), artefactsOf("BrakeSystemPlausibilityDevice", "elec.electrical"));
    }

    /**
     * 6.3-A Backfire relief analysis (THERMO). THERMO deletes the backfire relief analysis (the relief valve in
     * DES is kept), then the Variability Engineer removes thermo.BackfireProtection and its realisation.
     * The feature is deprecated in the configuration of CV2 (the only car that selects it).
     */
    @Test
    @DisplayName("6.3-A Backfire relief analysis (THERMO)")
    public void scenario63A() {
        answerAlways("Delete artefact", "[FCPR] The feature BackfireProtection was removed")
                .because("Variability Engineer THERMO: with the relief analysis gone, backfire protection is no longer an analysed "
                        + "option; its remaining thermal artefacts are deleted with it (the relief valve of DES is not traced to "
                        + "the feature and stays).");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Delete constraint", "[Constraint] The feature BackfireProtection was removed.").determined()
                .because("Determined: the constraint C039 names the removed feature and has no meaning any more; replacing the feature would change its intent.");
        answerRemainingDialogsWithDefaults();

        removeElement(ThermalAnalysisModel.class, null, "BackfireReliefAnalysis");
        changeFeatureModel(model -> removeFeature(model, "BackfireProtection"));

        assertFalse(existsIn(ThermalAnalysisModel.class, null, "BackfireProtection"));
        assertTrue(existsIn(CADDocument.class, "DES", "ReliefValveAndFlameArrestor"), "kept in DES");
        assertRemovedFromConfigurations("BackfireProtection", "CV2");
    }

    /**
     * 6.4-A CV1-chassis adapter (DES / THERMO). DES deletes the adapter frame (step 1); it was the only DES
     * realisation of des.TankSystemIntegration, and the Variability Engineer DES keeps the feature (6.1 step 2b: the
     * frame will be redesigned). The overlap CPR notifies the Thermodynamics Engineer about the overlapping
     * engine-conversion analysis, who adapts the THERMO model (step 2): the conversion system with its analysis is
     * deleted. The reverse Feature CPR then asks the Variability Engineer THERMO about thermo.EngineConversionToHydrogen,
     * which has no realisation in THERMO any more: it is removed (step 3). CV2 selects it: the feature is deprecated in
     * its configuration (VitruvOCL D1, step 3').
     */
    @Test
    @DisplayName("6.4-A CV1-chassis adapter (DES / THERMO)")
    public void scenario64A() {
        answer("Keep feature", "[FCPR] The feature TankSystemIntegration has no realisation")
                .because("Variability Engineer DES: integrating the tank into an existing chassis stays an option of the product "
                        + "line (CV2 uses it); the adapter frame will be redesigned, so the feature is kept although it has no "
                        + "realisation for now.");
        // PS 2 (THERMO): the THERMO feature has no realisation left after the THERMO change (step 3)
        answer("Remove feature", "[FCPR] The feature EngineConversionToHydrogen has no realisation")
                .because("Variability Engineer THERMO: without the adapter frame the conversion of the CV1 chassis is no longer "
                        + "built, and the Thermodynamics Engineer has deleted its analysis; the option is removed from the THERMO "
                        + "feature model.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Delete artefact", "[FCPR] The feature EngineConversionToHydrogen was removed.").derived()
                .because("Derived from the traces: the requirement ZIE-055 traces only the removed feature EngineConversionToHydrogen, so it is deleted.");
        answerAlways("Delete constraint", "[Constraint] The feature EngineConversionToHydrogen was removed.").determined()
                .because("Determined: the constraint C038 names the removed feature and has no meaning any more; replacing the feature would change its intent.");
        answerRemainingDialogsWithDefaults();

        removeElement(CADDocument.class, "DES", "CV1ChassisAdapterFrame");
        assertNotified("Thermodynamics Engineer", "CV1ChassisAdapterFrame", "was removed", "EngineConversionAnalysis");
        assertTrue(artefactsOf("TankSystemIntegration", "des.cad").isEmpty(), "TankSystemIntegration kept without realisation");
        // the Thermodynamics Engineer deletes the conversion system and its analysis
        removeElement(ThermalAnalysisModel.class, null, "EngineConversionToHydrogen");

        assertFalse(existsIn(ThermalAnalysisModel.class, null, "EngineConversionAnalysis"));
        boolean featureStillExists = read(List.of(UVLModel.class),
                view -> KARaceIngUtil.findFeature(root(view, UVLModel.class), "EngineConversionToHydrogen") != null);
        assertFalse(featureStillExists, "thermo.EngineConversionToHydrogen removed");
        assertTrue(existsIn(CADDocument.class, "DES", "HydrogenConversionParts"), "kept (traced to des.CombustionEngine)");
        assertRemovedFromConfigurations("EngineConversionToHydrogen", "CV2");
    }

    /**
     * 6.1-E Noise test (VAL / THERMO). VAL removes the noise test from the test bench (step 1); it was the only
     * realisation of val.NoiseTest. The reverse Feature CPR removes the trace link (2a) and asks the Variability
     * Engineer VAL about the feature without realisation (2b): it is kept. The exhaust system of THERMO overlaps the
     * test; the overlap CPR notifies the Thermodynamics Engineer (2c), who does not change THERMO.
     */
    @Test
    @DisplayName("6.1-E Noise test (VAL / THERMO)")
    public void scenario61E() {
        answer("Keep feature", "[FCPR] The feature NoiseTest has no realisation")
                .because("Variability Engineer VAL: the noise test is required by the rules for every combustion car; the test "
                        + "case is rewritten for the new test bench, so the feature stays and the missing realisation is accepted "
                        + "until then.");
        answerRemainingDialogsWithDefaults();

        removeElement(TestBenchConfiguration.class, null, "NoiseTest");

        assertTrue(artefactsOf("NoiseTest", "val.testbench").isEmpty(), "trace link of the removed test removed");
        boolean featureStillExists = read(List.of(UVLModel.class),
                view -> KARaceIngUtil.findFeature(root(view, UVLModel.class), "NoiseTest") != null);
        assertTrue(featureStillExists, "val.NoiseTest kept");
        assertNotified("Thermodynamics Engineer", "NoiseTest", "was removed", "ExhaustSystem");
    }
}
