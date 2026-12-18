package tools.vitruv.methodologisttemplate.vsum.karaceing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import UVLPackage.UVLModel;
import configurationPackage.Configuration;
import configurationPackage.ConfigurationModel;
import tools.vitruv.methodologisttemplate.consistency.karaceing.KARaceIngUtil;
import tools.vitruv.methodologisttemplate.model.bom.BOM;
import tools.vitruv.methodologisttemplate.model.cad.Assembly;
import tools.vitruv.methodologisttemplate.model.cad.Box;
import tools.vitruv.methodologisttemplate.model.cad.CADDocument;
import tools.vitruv.methodologisttemplate.model.cad.CadFactory;
import tools.vitruv.methodologisttemplate.model.cad.DocumentObject;
import tools.vitruv.methodologisttemplate.model.cad.Sketch;
import tools.vitruv.methodologisttemplate.model.electrical.Circuit;
import tools.vitruv.methodologisttemplate.model.electrical.Device;
import tools.vitruv.methodologisttemplate.model.electrical.DeviceKind;
import tools.vitruv.methodologisttemplate.model.electrical.ElectricalDesign;
import tools.vitruv.methodologisttemplate.model.electrical.ElectricalFactory;
import tools.vitruv.methodologisttemplate.model.simulink.Block;
import tools.vitruv.methodologisttemplate.model.simulink.SimuLinkFactory;
import tools.vitruv.methodologisttemplate.model.simulink.SimulinkModel;
import tools.vitruv.methodologisttemplate.model.simulink.SubSystem;
import tools.vitruv.methodologisttemplate.model.thermal.ThermalAnalysisModel;
import tools.vitruv.methodologisttemplate.model.thermal.ThermalFactory;
import tools.vitruv.methodologisttemplate.model.thermal.ThermalSystem;

/**
 * Scenario 3: a new solution-space artefact is added in one domain (concrete instances 3.1-A to 3.4-B).
 * The reverse Feature CPRs ask whether the new artefact is represented by a new feature, mapped to an
 * existing feature, or kept as a realisation detail; the overlap CPRs create 1:1 counterparts (BOM items,
 * Simulink blocks) without asking and notify the owners of the other overlapping artefacts; the ConfigCPRs add
 * new features to all configurations.
 */
public class Scenario3Test extends KARaceIngTestBase {

    @BeforeEach
    void loadInitialState(@TempDir Path storageFolder) {
        // initial state of the product line: the persisted VSUM in src/test/resources/initialstate
        openInitialState(storageFolder);
    }


    private void addToCad(String document, String parent, DocumentObject element) {
        change(List.of(CADDocument.class), view -> {
            Assembly container = get(root(view, CADDocument.class, document), parent);
            container.getChildren().add(element);
        });
    }

    private static Assembly assembly(String name) {
        Assembly assembly = CadFactory.eINSTANCE.createAssembly();
        assembly.setName(name);
        return assembly;
    }

    private static Box box(String name) {
        Box box = CadFactory.eINSTANCE.createBox();
        box.setName(name);
        return box;
    }

    private void addDevice(String circuit, String name, DeviceKind kind) {
        change(List.of(ElectricalDesign.class), view -> {
            Circuit container = get(root(view, ElectricalDesign.class), circuit);
            Device device = ElectricalFactory.eINSTANCE.createDevice();
            device.setName(name);
            device.setKind(kind);
            container.getElements().add(device);
        });
    }

    private void addSimulinkElement(String subsystem, String name, boolean asSubSystem) {
        change(List.of(SimulinkModel.class), view -> {
            SubSystem container = get(root(view, SimulinkModel.class), subsystem);
            Block block = asSubSystem ? SimuLinkFactory.eINSTANCE.createSubSystem() : SimuLinkFactory.eINSTANCE.createBlock();
            block.setName(name);
            container.getSubBlocks().add(block);
        });
    }

    /**
     * 3.1-A XPulse inverter in the electrical design (ELEC / SIM). The Electrical Engineer adds the XPulse
     * inverter (ANF-608) to the HV system. The reverse Feature CPR adds the missing motor-controller
     * feature below elec.HighVoltage; the traction-system control of SIM mirrors the devices of the HV system
     * (old inverter), so the overlap CPR creates the inverter block there (1:1, no dialog), and the new inverter
     * is ordered like the old one (BOM item).
     */
    @Test
    @DisplayName("3.1-A XPulse inverter in the electrical design (ELEC / SIM)")
    public void scenario31A() {
        answer("New feature", "[FCPR] The new Device XPulseInverter in the ELEC model has no feature")
                .because("Variability Engineer ELEC: the XPulse inverter is an alternative motor controller (ANF-608) that not "
                        + "every electric car gets; mapping it to elec.HighVoltage would put it into every car with an HV system.");
        answer("New group", "[FCPR] Should the new feature XPulseInverter be added in a new group below HighVoltage")
                .because("Variability Engineer ELEC: the groups below HighVoltage are mandatory parts of every HV system and the "
                        + "alternative of the enclosures; the inverter is none of them.");
        // the same question comes for the SIM block (choices below TractionSystemControl), so it is answered by its choices
        answerAlwaysOneOf(List.of("HighVoltage", "TractionSystemControl"), "[FCPR] Below which feature should the new group of the new feature XPulseInverter")
                .because("Variability Engineer ELEC: the motor controller belongs to the HV system as a whole, not to one of its "
                        + "parts such as the accumulator. For the SIM block the group goes below the feature of its containing "
                        + "element, TractionSystemControl.");
        // 2026-12-17: answers to the dialogs that no answer of the test covered in the run of 2026-12-17 (runs/after-1)
        answerAlways("New group", "[FCPR] Should the new feature XPulseInverter be added in a new group below TractionSystemControl").derived()
                .because("Derived from the feature model: TractionSystemControl has no group of the kind the new feature XPulseInverter gets.");
        answer("Optional", "[FCPR] In which kind of group below HighVoltage should the new feature XPulseInverter")
                .because("The old inverter stays a valid choice for existing cars, so the new inverter is optional.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("New feature", "[FCPR] The new Block XPulseInverter in the SIM model has no feature.").derived()
                .because("Derived from the correspondences: XPulseInverter mirrors XPulseInverter (ELEC), whose features belong to another domain, so the SIM block gets a new SIM feature (2026-12-17: the rule no longer offers the features of the overlapping element, which led to the same new feature).");
        answerAlways("Optional", "[FCPR] In which kind of group below TractionSystemControl should the new feature XPulseInverter be added?").derived()
                .because("Derived from the feature model: XPulseInverter mirrors an element whose feature is optional, so the new feature is optional too.");
        answerAlways("Features of the overlapping element XPulseInverter (ELEC)", "[FCPR] The new Item ELEC-XPulseInverter in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: ELEC-XPulseInverter is the counterpart of XPulseInverter (ELEC), whose features it realises.");
        answerRemainingDialogsWithDefaults();

        addDevice("HighVoltage", "XPulseInverter", DeviceKind.INVERTER);

        assertEquals(List.of("XPulseInverter"), artefactsOf("XPulseInverter", "elec.electrical"));
        assertTrue(correspondingNames("elec.electrical", "XPulseInverter", "overlap", "sim.simulink").contains("XPulseInverter"));
        read(List.of(SimulinkModel.class), view -> {
            assertTrue(childNames(get(root(view, SimulinkModel.class), "TractionSystemControl")).contains("XPulseInverter"));
            return null;
        });
        assertAddedUnselected("EV3", "XPulseInverter");
    }

    /**
     * 3.1-B Lidar mount at the nose (CRASH / AERO). The Crash Structure Engineer adds a lidar bracket at the
     * anti-intrusion plate. The reverse Feature CPR maps it to crash.AntiIntrusionPlate; the overlap CPR
     * notifies the Aerodynamics Engineer, who has to reserve the space in front of the AIP in the nose /
     * front-wing model (CAD parts are not mirrored across roles).
     */
    @Test
    @DisplayName("3.1-B Lidar mount at the nose (CRASH / AERO)")
    public void scenario31B() {
        // 2026-12-18 (reverse subtree walk): the target is the feature of the containing element itself, so the answer
        // "Existing feature" + "AntiIntrusionPlate" became "Feature of the containing element"
        answer("Feature of the containing element", "[FCPR] The new Box NoseLidarBracket in the CRASH model has no feature")
                .because("Variability Engineer CRASH: the bracket is bolted to the anti-intrusion plate and exists in every car "
                        + "that has the plate; it adds no variability of its own. crash.AntiIntrusionPlate is the feature of the "
                        + "part the bracket is attached to.");
        answerRemainingDialogsWithDefaults();

        addToCad("CRASH", "AntiIntrusionPlate", box("NoseLidarBracket"));

        assertEquals(List.of("AntiIntrusionPlate"), featuresOf("crash.cad", "NoseLidarBracket"));
        assertNotified("Aerodynamics Engineer", "AntiIntrusionPlate", "NoseLidarBracket added", "AeroDevices", "CFD");
    }

    /**
     * 3.1-C ROS2 software stack (SIM). The Simulation Engineer adds ROS2 nodes for the AS state machine and
     * the safety monitoring. The reverse Feature CPR maps them to sim.ASStateMachine / sim.ASFunctionalSafety;
     * the overlap CPR notifies the Electrical Engineer, whose AS electrics (CarPC network configuration) overlap
     * the state machine and have to follow the migration.
     */
    @Test
    @DisplayName("3.1-C ROS2 software stack (SIM)")
    public void scenario31C() {
        // 2026-12-18 (reverse subtree walk): both targets are the feature of the containing element itself, so the answers
        // "Existing feature" + "ASStateMachine" / "ASFunctionalSafety" became "Feature of the containing element"
        answer("Feature of the containing element", "[FCPR] The new Block ROS2StateMachineNode in the SIM model has no feature")
                .because("Variability Engineer SIM: ROS2 replaces ROS1 as the implementation of the AS state machine in every "
                        + "autonomous car; the middleware is no product decision, so no new feature. The node implements "
                        + "sim.ASStateMachine.");
        answer("Feature of the containing element", "[FCPR] The new Block ROS2SafetyMonitorNode in the SIM model has no feature")
                .because("As for the state machine node: the ROS2 safety monitor implements the existing functional safety, "
                        + "sim.ASFunctionalSafety.");
        answerRemainingDialogsWithDefaults();

        addSimulinkElement("ASStateMachine", "ROS2StateMachineNode", false);
        addSimulinkElement("ASFunctionalSafety", "ROS2SafetyMonitorNode", false);

        assertEquals(List.of("ASStateMachine"), featuresOf("sim.simulink", "ROS2StateMachineNode"));
        assertEquals(List.of("ASFunctionalSafety"), featuresOf("sim.simulink", "ROS2SafetyMonitorNode"));
        assertNotified("Electrical Engineer", "ROS2StateMachineNode", "was added to ASStateMachine", "AutonomousSystemElectrics");
    }

    /**
     * 3.1-D Analog manometer at the H2 tank (DES). The Design Engineer adds the manometer between the
     * on-tank device and the pressure regulator. The reverse Feature CPR maps it to des.PressureRegulator;
     * the tank is ordered, so the overlap CPR adds the manometer to the BOM (1:1, no dialog).
     */
    @Test
    @DisplayName("3.1-D Analog manometer at the H2 tank (DES)")
    public void scenario31D() {
        answer("Existing feature", "[FCPR] The new Box AnalogManometer in the DES model has no feature")
                .because("Variability Engineer DES: the manometer is a mandatory inspection aid of the pressure regulator in every "
                        + "hydrogen car (no option), so it is traced to the existing feature instead of the BOM-derived one.");
        // 2026-12-18 (reverse subtree walk): one question from HydrogenTank, the feature of the containing element
        answer("PressureRegulator", "[FCPR] To which existing feature should AnalogManometer", "Current feature: HydrogenTank.")
                .because("The manometer reads the pressure behind des.PressureRegulator.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Features of the overlapping element AnalogManometer (DES)", "[FCPR] The new Item DES-AnalogManometer in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-AnalogManometer is the counterpart of AnalogManometer (DES), whose features it realises.");
        answerRemainingDialogsWithDefaults();

        addToCad("DES", "HydrogenTank", box("AnalogManometer"));

        assertEquals(List.of("PressureRegulator"), featuresOf("des.cad", "AnalogManometer"));
        read(List.of(BOM.class), view -> {
            assertNotNull(find(root(view, BOM.class), "DES-AnalogManometer"), "BOM item for the manometer (id convention <ROLE>-<part>)");
            return null;
        });
    }

    /**
     * 3.2-A Real-time battery cell model (SIM) and BMS interface (ELEC). SIM adds the real-time cell model
     * (the overlap CPR notifies the Electrical Engineer, whose HV system overlaps the traction-system control);
     * ELEC adds the cell-data CAN interface, which the reverse Feature CPR maps to elec.BatteryManagementSystem.
     */
    @Test
    @DisplayName("3.2-A Real-time battery cell model (SIM) and BMS interface (ELEC)")
    public void scenario32A() {
        // PS 2 (ELEC): the new SS-2 artefact is traced to an existing ELEC feature (step 3a)
        // 2026-12-18 (reverse subtree walk): the target is the feature of the containing element itself, so the answer
        // "Existing feature" + "BatteryManagementSystem" became "Feature of the containing element"
        answer("Feature of the containing element", "[FCPR] The new Device CellDataCANInterface in the ELEC model has no feature")
                .because("Variability Engineer ELEC: every BMS must send the cell data the real-time cell model needs; the interface "
                        + "is part of the BMS, not an option. The interface is a port of elec.BatteryManagementSystem.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Feature of the containing element", "[FCPR] The new SubSystem RealTimeCellModel in the SIM model has no feature.").derived()
                .because("Derived from the mapping: RealTimeCellModel is part of TractionSystemControl, which realises TractionSystemControl; the requirement introduces no feature of its own for it.");
        answerRemainingDialogsWithDefaults();

        addSimulinkElement("TractionSystemControl", "RealTimeCellModel", true);
        addDevice("BatteryManagementSystem", "CellDataCANInterface", DeviceKind.CONTROL_UNIT);

        assertNotified("Electrical Engineer", "RealTimeCellModel", "was added to TractionSystemControl", "HighVoltage");
        assertEquals(List.of("BatteryManagementSystem"), featuresOf("elec.electrical", "CellDataCANInterface"));
    }

    /**
     * 3.2-B Side-pod tank dynamics (KIN) and tank position (DES). KIN adds a suspension set-up for the
     * shifted tank mass (mapped to kin.SuspensionAdaptationForTankMass); DES lowers the tank in the side pod
     * (mapped to the existing design option des.SidePodMounting).
     */
    @Test
    @DisplayName("3.2-B Side-pod tank dynamics (KIN) and tank position (DES)")
    public void scenario32B() {
        // 2026-12-18 (reverse subtree walk): the target is the feature of the containing element itself, so the answer
        // "Existing feature" + "SuspensionAdaptationForTankMass" became "Feature of the containing element"
        answer("Feature of the containing element", "[FCPR] The new Sketch TankMassSuspensionSetup in the KIN model has no feature")
                .because("Variability Engineer KIN: the set-up realises the existing option of adapting the suspension to the "
                        + "tank mass; it adds no new choice for a product. kin.SuspensionAdaptationForTankMass is exactly the "
                        + "variability the set-up realises.");
        // PS 2 (DES): traced to the existing design option (step 3a)
        answer("Existing feature", "[FCPR] The new Assembly LoweredTankPosition in the DES model has no feature")
                .because("Variability Engineer DES: the lowered position is a detail of the existing side-pod tank option, not a "
                        + "new choice; a new feature would let configurations select it without the side pod.");
        // 2026-12-18 (reverse subtree walk): one question from HydrogenStorageSystem, the feature of the containing element
        answer("SidePodMounting", "[FCPR] To which existing feature should LoweredTankPosition", "Current feature: HydrogenStorageSystem.")
                .because("The lowered tank only exists in the side pod: des.SidePodMounting.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Features of the overlapping element LoweredTankPosition (DES)", "[FCPR] The new Item DES-LoweredTankPosition in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-LoweredTankPosition is the counterpart of LoweredTankPosition (DES), whose features it realises.");
        answerRemainingDialogsWithDefaults();

        Sketch setup = CadFactory.eINSTANCE.createSketch();
        setup.setName("TankMassSuspensionSetup");
        addToCad("KIN", "SuspensionAdaptationForTankMass", setup);
        addToCad("DES", "HydrogenStorageSystem", assembly("LoweredTankPosition"));

        assertEquals(List.of("SuspensionAdaptationForTankMass"), featuresOf("kin.cad", "TankMassSuspensionSetup"));
        assertEquals(List.of("SidePodMounting"), featuresOf("des.cad", "LoweredTankPosition"));
    }

    /**
     * 3.2-C Water-injection system (THERMO) and intake (DES). THERMO adds the water-injection model (mapped
     * to thermo.WaterInjection); DES adds injector bosses (mapped to des.IntakeSystem; the overlap CPR notifies
     * the Thermodynamics Engineer, whose water-injection model overlaps the intake) and a water tank, for which a
     * new feature des.WaterTank is added.
     */
    @Test
    @DisplayName("3.2-C Water-injection system (THERMO) and intake (DES)")
    public void scenario32C() {
        // 2026-12-18 (reverse subtree walk): both targets below are the feature of the containing element itself, so the
        // answers "Existing feature" + "WaterInjection" / "IntakeSystem" became "Feature of the containing element"
        answer("Feature of the containing element", "[FCPR] The new ThermalSystem WaterInjectionModel in the THERMO model has no feature")
                .because("Variability Engineer THERMO: the model analyses the existing option thermo.WaterInjection, the "
                        + "feature the analysis belongs to.");
        // PS 2 (DES): one SS-2 artefact is traced to an existing DES feature (3a), the other one needs a new DES feature (3b)
        answer("Feature of the containing element", "[FCPR] The new Box InjectorBosses in the DES model has no feature")
                .because("Variability Engineer DES: the bosses are machined into every intake manifold so that one intake fits cars "
                        + "with and without water injection; they belong to des.IntakeSystem. The bosses are part of the intake.");
        answer("New feature", "[FCPR] The new Assembly WaterTank in the DES model has no feature")
                .because("Variability Engineer DES: only cars with water injection carry the water tank (mass, packaging); DES has "
                        + "no feature for it, so a new DES feature is added (the DES problem space did not reflect the change).");
        answer("Existing group", "[FCPR] Should the new feature WaterTank be added in a new group")
                .because("Variability Engineer DES: cars without water injection are still valid products, so the tank is optional; "
                        + "IntakeSystem already has an optional group, and joining it means the same as a new optional group.");
        answer("Optional group below IntakeSystem (IntakeMountingMaterials)", "[FCPR] To which existing group should the new feature WaterTank")
                .because("The optional group below IntakeSystem, next to the intake mounting materials.");
        answerRemainingDialogsWithDefaults();

        change(List.of(ThermalAnalysisModel.class), view -> {
            ThermalSystem waterInjection = get(root(view, ThermalAnalysisModel.class), "WaterInjection");
            ThermalSystem model = ThermalFactory.eINSTANCE.createThermalSystem();
            model.setName("WaterInjectionModel");
            waterInjection.getElements().add(model);
        });
        addToCad("DES", "IntakeSystem", box("InjectorBosses"));
        addToCad("DES", "IntakeSystem", assembly("WaterTank"));

        assertEquals(List.of("WaterInjection"), featuresOf("thermo.thermal", "WaterInjectionModel"));
        assertEquals(List.of("IntakeSystem"), featuresOf("des.cad", "InjectorBosses"));
        assertNotified("Thermodynamics Engineer", "IntakeSystem", "InjectorBosses added", "WaterInjection");
        assertEquals(List.of("WaterTank"), featuresOf("des.cad", "WaterTank"));
        boolean sameGroup = read(List.of(UVLModel.class), view -> {
            UVLModel model = root(view, UVLModel.class);
            return KARaceIngUtil.findFeature(model, "WaterTank").getGroup() == KARaceIngUtil.findFeature(model, "IntakeMountingMaterials").getGroup();
        });
        assertTrue(sameGroup, "WaterTank joined the optional group of IntakeMountingMaterials");
        assertAddedUnselected("CV2", "WaterTank");
    }

    /**
     * 3.3-A New accumulator attachment (DES). The Design Engineer adds the attachment brackets of the
     * accumulator container; the reverse Feature CPR adds the mandatory part des.AccumulatorMounting below
     * des.AccumulatorContainer. The configuration of EV3 contains the new part (not selected).
     */
    @Test
    @DisplayName("3.3-A New accumulator attachment (DES)")
    public void scenario33A() {
        answer("New feature", "[FCPR] The new Assembly AccumulatorMounting in the DES model has no feature")
                .because("Variability Engineer DES: the attachment is specified by the rules for every accumulator and is tracked "
                        + "as a part of the product line of its own (it is inspected separately).");
        answer("New group", "[FCPR] Should the new feature AccumulatorMounting be added in a new group")
                .because("Variability Engineer DES: the only group below AccumulatorContainer is the alternative of the container "
                        + "materials; the attachment is not a material.");
        answer("AccumulatorContainer", "[FCPR] Below which feature should the new group of the new feature AccumulatorMounting")
                .because("Variability Engineer DES: every container needs the attachment, whatever its material, so the group goes "
                        + "below AccumulatorContainer, not below one of the materials.");
        answer("Mandatory", "[FCPR] In which kind of group below AccumulatorContainer should the new feature AccumulatorMounting")
                .because("Every accumulator container needs the attachment, so the feature is mandatory; existing configurations "
                        + "that do not select it become outdated (VitruvOCL T3).");
        answerRemainingDialogsWithDefaults();

        addToCad("DES", "AccumulatorContainer", assembly("AccumulatorMounting"));

        assertEquals(List.of("AccumulatorMounting"), featuresOf("des.cad", "AccumulatorMounting"));
        assertAddedUnselected("EV3", "AccumulatorMounting");
    }

    /**
     * 3.4-A Merged CarPC/MCU (ELEC) and software deployment (SIM). ELEC adds the merged compute unit; the AS
     * state machine and the status indication of SIM mirror the devices of the AS electrics (ROS1 bridge port), so
     * the overlap CPR creates a block for the unit in both (1:1, no dialog); the Variability Engineer SIM adds the
     * alternative sim.ComputePlatform = SeparateCarPCAndMCU | MergedComputeUnit, which is added to the
     * configuration of EV3 (not selected). The FCPR realises ComputePlatform as a Block of the SIM model;
     * since a Block cannot contain elements, the alternatives below it have no SIM realisation (the
     * pattern reports "cannot contain new elements").
     */
    @Test
    @DisplayName("3.4-A Merged CarPC/MCU (ELEC) and software deployment (SIM)")
    public void scenario34A() {
        // below the SIM model the FCPR offers the contained types of SimulinkModel (Block, connections, ...);
        // a Block contains nothing, so the two alternatives below ComputePlatform get no SIM element
        answerNewElementForFeature("ComputePlatform", "Block")
                .because("Variability Engineer SIM: the deployment target of the software is a new decision of the SIM product "
                        + "line; it is realised by a deployment block of the Simulink model.");
        answer(NEW, "map the new feature SeparateCarPCAndMCU to an existing element")
                .because("No existing SIM element describes the deployment on separate CarPC and MCU.");
        answer(NEW, "map the new feature MergedComputeUnit to an existing element")
                .because("No existing SIM element describes the deployment on the merged unit.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Feature of the containing element", "[FCPR] The new Device MergedComputeUnit in the ELEC model has no feature.").derived()
                .because("Derived from the mapping: MergedComputeUnit is part of AutonomousSystemElectrics, which realises AutonomousSystemElectrics; the requirement introduces no feature of its own for it.");
        answerAlways("New feature", "[FCPR] The new Block MergedComputeUnit in the SIM model has no feature.").derived()
                .because("Derived from the correspondences: MergedComputeUnit mirrors MergedComputeUnit (ELEC), whose features belong to another domain, so the SIM block gets a new SIM feature (2026-12-17: the rule no longer offers the features of the overlapping element, which led to the same new feature).");
        answerAlways("Optional", "[FCPR] In which kind of group below StatusIndication should the new feature MergedComputeUnit be added?").derived()
                .because("Derived from the feature model: MergedComputeUnit mirrors an element whose feature is optional, so the new feature is optional too.");
        answerAlways("New group", "[FCPR] Should the new feature MergedComputeUnit be added in a new group below ASStateMachine or one of its features, or to an existing group?").derived()
                .because("Derived from the feature model: ASStateMachine has no group of the kind the new feature MergedComputeUnit gets.");
        answerAlways("ASStateMachine", "[FCPR] Below which feature should the new group of the new feature MergedComputeUnit be created?").determined()
                .because("Determined by containment: the new element is part of the element realising ASStateMachine, so its group goes below ASStateMachine.");
        answerAlways("Optional", "[FCPR] In which kind of group below ASStateMachine should the new feature MergedComputeUnit be added?").derived()
                .because("Derived from the feature model: MergedComputeUnit mirrors an element whose feature is optional, so the new feature is optional too.");
        answerRemainingDialogsWithDefaults();

        addDevice("AutonomousSystemElectrics", "MergedComputeUnit", DeviceKind.CONTROL_UNIT);
        changeFeatureModel(model -> addFeatures(model, "Simulation", "Mandatory", "ComputePlatform"));
        changeFeatureModel(model -> addFeatures(model, "ComputePlatform", "Alternative", "SeparateCarPCAndMCU", "MergedComputeUnit"));

        assertTrue(correspondingNames("elec.electrical", "MergedComputeUnit", "overlap", "sim.simulink").contains("MergedComputeUnit"));
        assertEquals(List.of("ComputePlatform"), artefactsOf("ComputePlatform", "sim.simulink"));
        assertAddedUnselected("EV3", "ComputePlatform");
    }

    /**
     * 3.4-B Halfcoque for the hydrogen line (CRASH) and frame-mounted tank (DES). CRASH adds the halfcoque and
     * the steel rear frame; DES attaches the tank to the frame with four mounting points; the Variability
     * Engineer DES adds the design option des.FrameMountedTank (ANF-945) and maps it to the mounting points.
     * The configuration of CV2 contains the new option (not selected).
     */
    @Test
    @DisplayName("3.4-B Halfcoque for the hydrogen line (CRASH) and frame-mounted tank (DES)")
    public void scenario34B() {
        answerExistingElementForFeature("FrameMountedTank", "FrameMountingPoints")
                .because("Variability Engineer DES: the Design Engineer has already modelled the mounting points; the new design "
                        + "option is realised by them, so no second element is created.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Feature of the containing element", "[FCPR] The new Assembly Halfcoque in the CRASH model has no feature.").derived()
                .because("Derived from the mapping: Halfcoque is part of PrimaryStructure, which realises PrimaryStructure; the requirement introduces no feature of its own for it.");
        answerAlways("Feature of the containing element", "[FCPR] The new Assembly SteelRearFrame in the CRASH model has no feature.").derived()
                .because("Derived from the mapping: SteelRearFrame is part of PrimaryStructure, which realises PrimaryStructure; the requirement introduces no feature of its own for it.");
        answerAlways("Feature of the containing element", "[FCPR] The new Assembly FrameMountingPoints in the DES model has no feature.").derived()
                .because("Derived from the mapping: FrameMountingPoints is part of HydrogenTank, which realises HydrogenTank; the requirement introduces no feature of its own for it.");
        answerAlways("Features of the overlapping element FrameMountingPoints (DES)", "[FCPR] The new Item DES-FrameMountingPoints in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-FrameMountingPoints is the counterpart of FrameMountingPoints (DES), whose features it realises.");
        answerRemainingDialogsWithDefaults();

        addToCad("CRASH", "PrimaryStructure", assembly("Halfcoque"));
        addToCad("CRASH", "PrimaryStructure", assembly("SteelRearFrame"));
        addToCad("DES", "HydrogenTank", assembly("FrameMountingPoints"));
        changeFeatureModel(model -> addFeatures(model, "HydrogenStorageSystem", "Optional", "FrameMountedTank"));

        assertEquals(List.of("FrameMountingPoints"), artefactsOf("FrameMountedTank", "des.cad"));
        read(List.of(UVLModel.class), view -> {
            assertNotNull(KARaceIngUtil.findFeature(root(view, UVLModel.class), "FrameMountedTank"));
            return null;
        });
        assertAddedUnselected("CV2", "FrameMountedTank");
    }
}
