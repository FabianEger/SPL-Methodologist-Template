package tools.vitruv.methodologisttemplate.vsum.karaceing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import configurationPackage.Configuration;
import configurationPackage.ConfigurationModel;
import tools.vitruv.methodologisttemplate.consistency.karaceing.KARaceIngUtil;
import tools.vitruv.methodologisttemplate.model.cad.Assembly;
import tools.vitruv.methodologisttemplate.model.cad.Box;
import tools.vitruv.methodologisttemplate.model.cad.CADDocument;
import tools.vitruv.methodologisttemplate.model.cad.CadFactory;
import tools.vitruv.methodologisttemplate.model.electrical.Circuit;
import tools.vitruv.methodologisttemplate.model.electrical.Device;
import tools.vitruv.methodologisttemplate.model.electrical.DeviceKind;
import tools.vitruv.methodologisttemplate.model.electrical.ElectricalDesign;
import tools.vitruv.methodologisttemplate.model.electrical.ElectricalFactory;
import tools.vitruv.methodologisttemplate.model.requirements.RequirementsSpecification;
import tools.vitruv.methodologisttemplate.model.simulink.SimulinkModel;
import tools.vitruv.methodologisttemplate.model.thermal.ThermalAnalysisModel;
import tools.vitruv.methodologisttemplate.model.bom.BOM;

/**
 * Scenario 1: a new feature is added to the variability model of one domain (concrete instances
 * 1.1-A to 1.4-A of EvolutionScenarios/concrete_scenarios.tex).
 *
 * <p>Each test performs the evolution steps up to the point where the inconsistency would arise and
 * checks that the consistency preservation rules resolve it: the Feature CPRs create or map the
 * realisation of the new feature in the role's model, the overlap CPRs create the 1:1 counterparts (BOM
 * items, Simulink blocks) without asking and notify the owners of other overlapping artefacts, the reverse Feature CPRs represent new artefacts in the problem space, and
 * the ConfigCPRs add the feature to all configurations (not selected). Whether a configuration is still
 * a valid product is not checked here (VitruvOCL).
 */
public class Scenario1Test extends KARaceIngTestBase {

    @BeforeEach
    void loadInitialState(@TempDir Path storageFolder) {
        // initial state of the product line: the persisted VSUM in src/test/resources/initialstate
        openInitialState(storageFolder);
    }


    /**
     * 1.1-A New rule set FS2026 in PRJ. The Variability Engineer PRJ adds the alternative FS2026 to RuleSet.
     * Without consistency preservation the requirements specification and the configurations would not
     * reflect the new rule set. Expected: a new rule-set section FS2026 in the requirements specification
     * that corresponds to the feature, and all three configurations contain FS2026 (not selected).
     */
    @Test
    @DisplayName("1.1-A New rule set FS2026 in PRJ")
    public void scenario11A() {
        answerNewElementForFeature("FS2026", "Section")
                .because("PRJ documents every rule set in its own section of the requirements specification; FS2026 is a new set of "
                        + "rules, so no existing section can realise it.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> addFeatureToGroup(model, "RuleSet", 0, "FS2026"));

        read(List.of(RequirementsSpecification.class), view -> {
            var ruleSet = get(root(view, RequirementsSpecification.class), "RuleSet");
            assertTrue(childNames(ruleSet).contains("FS2026"), "rule-set section FS2026 created");
            return null;
        });
        assertEquals(List.of("FS2026"), artefactsOf("FS2026", "prj.requirements"));
        for (String car : List.of("EV3", "CV2", "CV1")) {
            Configuration configuration = readConfiguration(car);
            var fs2026 = configFeature(configuration, "FS2026");
            assertNotNull(fs2026, car + " contains FS2026");
            assertFalse(fs2026.isIsSelected(), car + " has not selected the new rule set");
        }
    }

    /**
     * 1.1-B Tank lifting device in DES. The Variability Engineer DES adds des.TankLiftingDevice (ANF-961,
     * ANF-962) below des.HydrogenTank (its presence condition is a constraint, which the UVL metamodel cannot
     * express). Expected: the tank assembly in the DES CAD model gets the lifting device, the BOM gets an item
     * for it, and the configuration of CV2 contains the new feature (not selected).
     */
    @Test
    @DisplayName("1.1-B Tank lifting device in DES")
    public void scenario11B() {
        answerNewElementForFeature("TankLiftingDevice", "Assembly")
                .because("The lifting device is new hardware that the DES CAD model does not contain yet; an assembly below the H2 "
                        + "tank takes its parts.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Features of the overlapping element TankLiftingDevice (DES)", "[FCPR] The new Item DES-TankLiftingDevice in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-TankLiftingDevice is the counterpart of TankLiftingDevice (DES), whose features it realises.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> addFeatures(model, "HydrogenTank", "Mandatory", "TankLiftingDevice"));

        read(List.of(CADDocument.class, BOM.class), view -> {
            Assembly tank = get(root(view, CADDocument.class, "DES"), "HydrogenTank");
            assertTrue(childNames(tank).contains("TankLiftingDevice"), "lifting device in the tank assembly");
            // the tank is ordered, so the new part gets its own item (1:1, no dialog), id <ROLE>-<part> (AR13)
            assertNotNull(find(root(view, BOM.class), "DES-TankLiftingDevice"), "BOM item for the lifting device");
            return null;
        });
        assertEquals(List.of("TankLiftingDevice"), artefactsOf("TankLiftingDevice", "des.cad"));
        assertTrue(correspondingNames("des.cad", "TankLiftingDevice", "overlap", "karaceing.bom").contains("DES-TankLiftingDevice"));
        assertNotified("Procurement Manager", "New BOM item DES-TankLiftingDevice");
        assertAddedUnselected("CV2", "TankLiftingDevice");
    }

    /**
     * 1.1-C Pouch-cell option in DES. The Variability Engineer DES adds the optional design option
     * des.PouchCellPackaging (ANF-850 to 854) below des.AccumulatorContainer. The existing cell-fixation
     * sketch of the container CAD realises the option: the Feature CPR maps the feature to this existing
     * element. The configuration of EV3 contains the new option (not selected).
     */
    @Test
    @DisplayName("1.1-C Pouch-cell option in DES")
    public void scenario11C() {
        answerExistingElementForFeature("PouchCellPackaging", "CellFixationSketch")
                .because("The pouch-cell option reuses the existing cell-fixation sketch of the accumulator container (only its "
                        + "dimensions differ), so no new CAD element is needed.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> addFeatures(model, "AccumulatorContainer", "Optional", "PouchCellPackaging"));

        assertEquals(List.of("CellFixationSketch"), artefactsOf("PouchCellPackaging", "des.cad"));
        assertAddedUnselected("EV3", "PouchCellPackaging");
    }

    /**
     * 1.2-A Hydrogen grounding in ELEC overlaps the tank CAD in DES. The Variability Engineer ELEC adds
     * elec.HydrogenGrounding (ANF-1013, 1015) below elec.SDCHydrogen; the Electrical Engineer realises it as a
     * grounding circuit. Since the shutdown circuit overlaps the H2 tank of DES, the overlap CPR notifies the
     * Design Engineer (no 1:1 counterpart: the geometry cannot be derived), who adds the grounding lug to the tank
     * assembly (ANF-1014); the lug is ordered like the tank (BOM item, 1:1).
     */
    @Test
    @DisplayName("1.2-A Hydrogen grounding in ELEC overlaps the tank CAD in DES")
    public void scenario12A() {
        answerNewElementForFeature("HydrogenGrounding", "Circuit")
                .because("The grounding of the tank is wired as a circuit of its own in the H2 shutdown circuit (ANF-1013); no "
                        + "existing circuit realises it.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Feature of the containing element", "[FCPR] The new Box HydrogenGroundingLug in the DES model has no feature.").derived()
                .because("Derived from the mapping: HydrogenGroundingLug is part of HydrogenTank, which realises HydrogenTank; the requirement introduces no feature of its own for it.");
        answerAlways("Features of the overlapping element HydrogenGroundingLug (DES)", "[FCPR] The new Item DES-HydrogenGroundingLug in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-HydrogenGroundingLug is the counterpart of HydrogenGroundingLug (DES), whose features it realises.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> addFeatures(model, "SDCHydrogen", "Optional", "HydrogenGrounding"));

        assertEquals(List.of("HydrogenGrounding"), artefactsOf("HydrogenGrounding", "elec.electrical"));
        assertNotified("Design Engineer", "HydrogenGrounding", "was added to SDCHydrogen", "HydrogenTank");
        read(List.of(CADDocument.class), view -> {
            Assembly tank = get(root(view, CADDocument.class, "DES"), "HydrogenTank");
            assertFalse(childNames(tank).contains("HydrogenGroundingLug"), "no CAD element is created automatically");
            return null;
        });
        // the Design Engineer adds the grounding lug to the tank
        change(List.of(CADDocument.class), view -> {
            Assembly tank = get(root(view, CADDocument.class, "DES"), "HydrogenTank");
            Box lug = CadFactory.eINSTANCE.createBox();
            lug.setName("HydrogenGroundingLug");
            tank.getChildren().add(lug);
        });
        read(List.of(CADDocument.class, BOM.class), view -> {
            assertTrue(childNames(get(root(view, CADDocument.class, "DES"), "HydrogenTank")).contains("HydrogenGroundingLug"), "grounding lug at the tank");
            assertNotNull(find(root(view, BOM.class), "DES-HydrogenGroundingLug"), "the lug is ordered");
            return null;
        });
        assertAddedUnselected("CV2", "HydrogenGrounding");
    }

    /**
     * 1.2-B Debris shield in DES overlaps the monocoque CAD in CRASH. The Variability Engineer DES adds
     * des.H2DebrisShield (ANF-939 to 942); the Design Engineer models the shield with four mounting points.
     * The H2 storage system of DES overlaps the primary structure of CRASH (shared space, K9): the Crash
     * Structure Engineer is notified about the shield and its mounting points; parts are not mirrored, CRASH
     * models its own inserts. The shield and the mounting points are ordered (BOM items, 1:1).
     */
    @Test
    @DisplayName("1.2-B Debris shield in DES overlaps the monocoque CAD in CRASH")
    public void scenario12B() {
        answerNewElementForFeature("H2DebrisShield", "Assembly")
                .because("The debris shield is a new part with its own mounting points: an assembly of the H2 storage system.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Features of the overlapping element H2DebrisShield (DES)", "[FCPR] The new Item DES-H2DebrisShield in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-H2DebrisShield is the counterpart of H2DebrisShield (DES), whose features it realises.");
        answerAlways("Feature of the containing element", "[FCPR] The new Box MountingPoint1 in the DES model has no feature.").derived()
                .because("Derived from the mapping: MountingPoint1 is part of H2DebrisShield, which realises H2DebrisShield; the requirement introduces no feature of its own for it.");
        answerAlways("Feature of the containing element", "[FCPR] The new Box MountingPoint2 in the DES model has no feature.").derived()
                .because("Derived from the mapping: MountingPoint2 is part of H2DebrisShield, which realises H2DebrisShield; the requirement introduces no feature of its own for it.");
        answerAlways("Feature of the containing element", "[FCPR] The new Box MountingPoint3 in the DES model has no feature.").derived()
                .because("Derived from the mapping: MountingPoint3 is part of H2DebrisShield, which realises H2DebrisShield; the requirement introduces no feature of its own for it.");
        answerAlways("Feature of the containing element", "[FCPR] The new Box MountingPoint4 in the DES model has no feature.").derived()
                .because("Derived from the mapping: MountingPoint4 is part of H2DebrisShield, which realises H2DebrisShield; the requirement introduces no feature of its own for it.");
        answerAlways("Features of the overlapping element MountingPoint1 (DES)", "[FCPR] The new Item DES-MountingPoint1 in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-MountingPoint1 is the counterpart of MountingPoint1 (DES), whose features it realises.");
        answerAlways("Features of the overlapping element MountingPoint2 (DES)", "[FCPR] The new Item DES-MountingPoint2 in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-MountingPoint2 is the counterpart of MountingPoint2 (DES), whose features it realises.");
        answerAlways("Features of the overlapping element MountingPoint3 (DES)", "[FCPR] The new Item DES-MountingPoint3 in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-MountingPoint3 is the counterpart of MountingPoint3 (DES), whose features it realises.");
        answerAlways("Features of the overlapping element MountingPoint4 (DES)", "[FCPR] The new Item DES-MountingPoint4 in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-MountingPoint4 is the counterpart of MountingPoint4 (DES), whose features it realises.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> addFeatures(model, "HydrogenStorageSystem", "Optional", "H2DebrisShield"));
        change(List.of(CADDocument.class), view -> {
            Assembly shield = get(root(view, CADDocument.class, "DES"), "H2DebrisShield");
            for (int i = 1; i <= 4; i++) {
                Box mountingPoint = CadFactory.eINSTANCE.createBox();
                mountingPoint.setName("MountingPoint" + i);
                shield.getChildren().add(mountingPoint);
            }
        });

        assertNotified("Crash Structure Engineer", "HydrogenStorageSystem", "H2DebrisShield added", "PrimaryStructure");
        assertNotified("Crash Structure Engineer", "HydrogenStorageSystem", "MountingPoint3 added", "PrimaryStructure");
        read(List.of(CADDocument.class, BOM.class), view -> {
            Assembly primaryStructure = get(root(view, CADDocument.class, "CRASH"), "PrimaryStructure");
            assertNull(find(primaryStructure, "H2DebrisShield"), "parts are not mirrored into the CRASH model");
            assertNotNull(find(root(view, BOM.class), "DES-MountingPoint3"), "the mounting points are ordered");
            return null;
        });
    }

    /**
     * 1.2-C Shared cell temperature sensors in ELEC overlap the cell model in SIM. The Variability Engineer
     * ELEC adds the design option elec.SharedTemperatureSensors (ANF-883) below the cell temperature
     * monitoring of the BMS. The new circuit has no 1:1 counterpart in SIM (the derating does not mirror the
     * monitoring circuits): the Simulation Engineer is notified to update the signal assumptions of the derating.
     */
    @Test
    @DisplayName("1.2-C Shared cell temperature sensors in ELEC overlap the cell model in SIM")
    public void scenario12C() {
        answerNewElementForFeature("SharedTemperatureSensors", "Circuit")
                .because("Sharing the cell temperature sensors changes the wiring of the cell temperature monitoring of the BMS: "
                        + "a circuit of its own, so that the dedicated-sensor variant stays unchanged.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> addFeatures(model, "CellTemperatureMonitoring", "Optional", "SharedTemperatureSensors"));

        assertNotified("Simulation Engineer", "SharedTemperatureSensors", "CellTemperatureMonitoring", "CellTemperatureDerating");
        read(List.of(SimulinkModel.class), view -> {
            var derating = get(root(view, SimulinkModel.class), "CellTemperatureDerating");
            assertFalse(childNames(derating).contains("SharedTemperatureSensors"), "no block is created for a circuit");
            return null;
        });
        assertAddedUnselected("EV3", "SharedTemperatureSensors");
    }

    /**
     * 1.3-A Tank defuelling system in DES and valve power supply in ELEC. DES adds des.TankDefuellingSystem
     * (ANF-965, 966) and designs the manual valve and the Maximator port; ELEC adds an independent power
     * supply for the non-manual valves (ANF-967, FUN-114). The reverse Feature CPR represents the new
     * ELEC artefact in the ELEC variability model (new feature elec.ValvePowerSupply below SDCHydrogen).
     */
    @Test
    @DisplayName("1.3-A Tank defuelling system in DES and valve power supply in ELEC")
    public void scenario13A() {
        answerNewElementForFeature("TankDefuellingSystem", "Assembly")
                .because("The defuelling system is new hardware (manual valve, Maximator port) in the H2 storage system.");
        // PS 2 (ELEC): the new SS-2 artefact is not yet reflected in the ELEC part of the feature model (step 4a)
        answer("New feature", "[FCPR] The new Device ValvePowerSupply in the ELEC model has no feature")
                .because("Variability Engineer ELEC: only cars with the tank defuelling system need the independent valve supply "
                        + "(ANF-967); mapping it to SDCHydrogen would put it into every hydrogen car, so it becomes a design option "
                        + "of its own in the ELEC feature model.");
        // 2026-12-13: SDCHydrogen has no group and no feature below it, so the rule asks neither for the group nor for the
        // parent of the new group
        answer("Optional", "[FCPR] In which kind of group below SDCHydrogen should the new feature ValvePowerSupply")
                .because("A hydrogen shutdown circuit without the extra supply is still a valid product (cars without defuelling "
                        + "system), so the feature is optional, not mandatory.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Features of the overlapping element TankDefuellingSystem (DES)", "[FCPR] The new Item DES-TankDefuellingSystem in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-TankDefuellingSystem is the counterpart of TankDefuellingSystem (DES), whose features it realises.");
        answerAlways("Feature of the containing element", "[FCPR] The new Box ManualValve in the DES model has no feature.").derived()
                .because("Derived from the mapping: ManualValve is part of TankDefuellingSystem, which realises TankDefuellingSystem; the requirement introduces no feature of its own for it.");
        answerAlways("Feature of the containing element", "[FCPR] The new Box MaximatorPort in the DES model has no feature.").derived()
                .because("Derived from the mapping: MaximatorPort is part of TankDefuellingSystem, which realises TankDefuellingSystem; the requirement introduces no feature of its own for it.");
        answerAlways("Features of the overlapping element ManualValve (DES)", "[FCPR] The new Item DES-ManualValve in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-ManualValve is the counterpart of ManualValve (DES), whose features it realises.");
        answerAlways("Features of the overlapping element MaximatorPort (DES)", "[FCPR] The new Item DES-MaximatorPort in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-MaximatorPort is the counterpart of MaximatorPort (DES), whose features it realises.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> addFeatures(model, "HydrogenStorageSystem", "Optional", "TankDefuellingSystem"));
        change(List.of(CADDocument.class), view -> {
            Assembly defuelling = get(root(view, CADDocument.class, "DES"), "TankDefuellingSystem");
            for (String part : List.of("ManualValve", "MaximatorPort")) {
                Box box = CadFactory.eINSTANCE.createBox();
                box.setName(part);
                defuelling.getChildren().add(box);
            }
        });
        change(List.of(ElectricalDesign.class), view -> {
            Circuit sdc = get(root(view, ElectricalDesign.class), "SDCHydrogen");
            Device supply = ElectricalFactory.eINSTANCE.createDevice();
            supply.setName("ValvePowerSupply");
            supply.setKind(DeviceKind.RELAY);
            sdc.getElements().add(supply);
        });

        read(List.of(UVLModel.class), view -> {
            var feature = KARaceIngUtil.findFeature(root(view, UVLModel.class), "ValvePowerSupply");
            assertNotNull(feature, "feature for the valve power supply");
            assertEquals("SDCHydrogen", KARaceIngUtil.parentFeature(feature).getName());
            return null;
        });
        assertEquals(List.of("ValvePowerSupply"), artefactsOf("ValvePowerSupply", "elec.electrical"));
        assertAddedUnselected("CV2", "ValvePowerSupply");
    }

    /**
     * 1.3-B Structural side pod in CRASH and tank integration in DES. CRASH adds crash.StructuralSidePod
     * (ANF-932 to 934); DES moves the H2 tank into the side pod (ZIE-030). The reverse Feature CPR maps the
     * new side-pod tank assembly to the existing design option des.SidePodMounting; the overlap CPR notifies
     * the Crash Structure Engineer, whose primary structure overlaps the H2 storage system.
     */
    @Test
    @DisplayName("1.3-B Structural side pod in CRASH and tank integration in DES")
    public void scenario13B() {
        answerNewElementForFeature("StructuralSidePod", "Assembly")
                .because("The structural side pod is new crash structure of the monocoque: an assembly of the primary structure.");
        // PS 2 (DES): the variability already exists in the DES feature model, only the trace link is missing (step 4b)
        answer("Existing feature", "[FCPR] The new Assembly SidePodTankAssembly in the DES model has no feature")
                .because("Variability Engineer DES: the tank in the side pod is the existing design option des.SidePodMounting "
                        + "(ZIE-030); a new feature would duplicate it, so the assembly is traced to the existing feature.");
        // 2026-12-18 (reverse subtree walk): one question from HydrogenStorageSystem, the feature of the containing element
        answer("SidePodMounting", "[FCPR] To which existing feature should SidePodTankAssembly", "Current feature: HydrogenStorageSystem.")
                .because("des.SidePodMounting is the DES feature that describes exactly this tank position.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Features of the overlapping element SidePodTankAssembly (DES)", "[FCPR] The new Item DES-SidePodTankAssembly in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-SidePodTankAssembly is the counterpart of SidePodTankAssembly (DES), whose features it realises.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> addFeatures(model, "PrimaryStructure", "Optional", "StructuralSidePod"));
        change(List.of(CADDocument.class), view -> {
            Assembly storage = get(root(view, CADDocument.class, "DES"), "HydrogenStorageSystem");
            Assembly sidePodTank = CadFactory.eINSTANCE.createAssembly();
            sidePodTank.setName("SidePodTankAssembly");
            storage.getChildren().add(sidePodTank);
        });

        assertEquals(List.of("SidePodMounting"), featuresOf("des.cad", "SidePodTankAssembly"));
        assertNotified("Crash Structure Engineer", "SidePodTankAssembly added", "PrimaryStructure");
        assertEquals(List.of("StructuralSidePod"), artefactsOf("StructuralSidePod", "crash.cad"));
    }

    /**
     * 1.3-C Dedicated vent lines in THERMO and their routing in DES. THERMO adds thermo.H2VentLines
     * (ANF-1010, 1011); the overlap CPR notifies the Design Engineer, whose H2 storage system overlaps the
     * ventilation. The Design Engineer adapts the DES model (step 3): the routing of the vent lines through the H2
     * storage compartment. The reverse Feature CPR asks the Variability Engineer DES how the routing is represented
     * in the DES feature model: it is mapped to the existing feature des.HydrogenStorageSystem (step 4b, trace link
     * to an existing feature of domain 2).
     */
    @Test
    @DisplayName("1.3-C Dedicated vent lines in THERMO and their routing in DES")
    public void scenario13C() {
        answerNewElementForFeature("H2VentLines", "ThermalSystem")
                .because("The dedicated vent lines are a thermal system of their own below the hydrogen ventilation, analysed "
                        + "separately from the tank-compartment ventilation.");
        answer("Feature of the containing element", "[FCPR] The new Assembly VentLineRouting in the DES model has no feature")
                .because("Variability Engineer DES: the feed-throughs and clips of the routing are designed into the storage "
                        + "compartment of every hydrogen car; whether a car has dedicated vent lines is decided in THERMO, so DES "
                        + "needs no feature of its own and the routing is traced to des.HydrogenStorageSystem.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Features of the overlapping element VentLineRouting (DES)", "[FCPR] The new Item DES-VentLineRouting in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-VentLineRouting is the counterpart of VentLineRouting (DES), whose features it realises.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> addFeatures(model, "HydrogenVentilation", "Optional", "H2VentLines"));

        assertEquals(List.of("H2VentLines"), artefactsOf("H2VentLines", "thermo.thermal"));
        assertNotified("Design Engineer", "H2VentLines", "was added to HydrogenVentilation", "HydrogenStorageSystem");
        read(List.of(ThermalAnalysisModel.class), view -> {
            assertNotNull(find(root(view, ThermalAnalysisModel.class), "H2VentLines"));
            return null;
        });
        // the Design Engineer routes the vent lines through the H2 storage compartment
        change(List.of(CADDocument.class), view -> {
            Assembly storage = get(root(view, CADDocument.class, "DES"), "HydrogenStorageSystem");
            Assembly routing = CadFactory.eINSTANCE.createAssembly();
            routing.setName("VentLineRouting");
            storage.getChildren().add(routing);
        });
        assertEquals(List.of("HydrogenStorageSystem"), featuresOf("des.cad", "VentLineRouting"));
    }

    /**
     * 1.4-A Two-tank system in DES and tank-valve relay in ELEC. DES adds the alternative group
     * SingleTank | TwoTanks below des.HydrogenTank; ELEC adds elec.SecondTankValveRelay below SDCHydrogen,
     * whose shutdown circuit overlaps the tank: the Design Engineer is notified about the relay (the constraint
     * {@code elec.SecondTankValveRelay <=> des.TwoTanks} is a cross-tree constraint, not an overlap). The
     * configuration of CV2 contains the new features (not selected).
     */
    @Test
    @DisplayName("1.4-A Two-tank system in DES and tank-valve relay in ELEC")
    public void scenario14A() {
        answerNewElementForFeature("SingleTank", "Assembly")
                .because("Each tank alternative is designed as an assembly of its own below the tank, so the variants do not "
                        + "share geometry by accident.");
        answerNewElementForFeature("TwoTanks", "Assembly")
                .because("As for SingleTank: the two-tank variant gets its own assembly below the tank.");
        answerNewElementForFeature("SecondTankValveRelay", "Device")
                .because("Electrical Engineer: the valve of the second tank is switched by a relay of its own in the hydrogen "
                        + "shutdown circuit.");
        // answers derived from the data of the V-SUM (2026-12-17, generated from the snapshots; see KARaceIngTestBase)
        answerAlways("Features of the overlapping element SingleTank (DES)", "[FCPR] The new Item DES-SingleTank in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-SingleTank is the counterpart of SingleTank (DES), whose features it realises.");
        answerAlways("Features of the overlapping element TwoTanks (DES)", "[FCPR] The new Item DES-TwoTanks in the KA-RaceIng BOM model has no feature.").derived()
                .because("Derived from the correspondences: DES-TwoTanks is the counterpart of TwoTanks (DES), whose features it realises.");
        answerRemainingDialogsWithDefaults();

        changeFeatureModel(model -> addFeatures(model, "HydrogenTank", "Alternative", "SingleTank", "TwoTanks"));
        changeFeatureModel(model -> addFeatures(model, "SDCHydrogen", "Optional", "SecondTankValveRelay"));

        assertNotified("Design Engineer", "SecondTankValveRelay", "was added to SDCHydrogen", "HydrogenTank");
        assertAddedUnselected("CV2", "SingleTank");
        assertAddedUnselected("CV2", "TwoTanks");
        assertAddedUnselected("CV2", "SecondTankValveRelay");
    }
}
