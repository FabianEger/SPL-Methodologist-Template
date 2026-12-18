package tools.vitruv.methodologisttemplate.vsum.karaceing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import UVLPackage.Cardinality;
import UVLPackage.Feature;
import UVLPackage.uvlFactory;
import configurationPackage.Configuration;
import configurationPackage.ConfigurationModel;
import tools.vitruv.methodologisttemplate.consistency.karaceing.KARaceIngUtil;

/**
 * The feature model as VitruvOCL constraints on the configurations of the VSUM (see {@link FeatureModelConstraints}):
 * the initial state satisfies all of them, and every rule detects a configuration that breaks it. The rules are
 * checked against the feature model in the VSUM (tree structure) and against the generated cross-tree constraints.
 */
public class FeatureModelConstraintsTest extends KARaceIngTestBase {

    @BeforeEach
    void loadInitialState(@TempDir Path storageFolder) {
        openInitialState(storageFolder);
    }

    /** Changes the configuration of the car in one view (the configuration model has no reactions of its own). */
    private void changeConfiguration(String car, Consumer<Configuration> modification) {
        change(List.of(ConfigurationModel.class), view -> modification.accept(configuration(view, car)));
    }

    private static void select(Configuration configuration, String feature, boolean selected) {
        configurationPackage.Feature f = configFeature(configuration, feature);
        assertTrue(f != null, feature + " in the configuration");
        f.setIsSelected(selected);
    }

    @Test
    @DisplayName("The initial state satisfies the tree structure and all cross-tree constraints")
    public void initialStateIsValid() {
        FeatureModelConstraints.Report report = checkConfigurations();
        assertTrue(report.notEvaluated().isEmpty(), "all constraints compile and evaluate: " + report.notEvaluated());
        assertEquals(11 + 114, report.constraints().size(), "11 tree / consistency / deprecation rules + 114 cross-tree constraints (C001-C113 from the models, C114 from extensions.py; 13 of them with a value comparison: presence part only)");
        assertTrue(report.valid(), report.summary() + " " + report.violations());
    }

    /**
     * 2026-12-13: the realisation rules (condition (iii.a)). Every concrete feature has an artefact (R1). R2 reports the
     * abstract features that have one: the 24 abstract features below the domain roots group the artefacts of their child
     * features (an assembly, a requirements section, a Simulink subsystem); the root feature and the domain roots are
     * exempt.
     */
    @Test
    @DisplayName("Realisation: every concrete feature has an artefact; the abstract features with an artefact are reported")
    public void realisationOfTheInitialState() {
        FeatureModelConstraints.Report report = FeatureModelConstraints.checkRealisation(vsum);
        assertTrue(report.notEvaluated().isEmpty(), "both rules compile and evaluate: " + report.notEvaluated());
        assertEquals(2, report.constraints().size(), report.summary());
        assertFalse(report.violated().contains("R1_ConcreteFeatureRealised"), report.summary() + " " + report.messages("R1_ConcreteFeatureRealised"));
        Set<String> abstractWithArtefact = Set.of("ActiveAirMovement", "AutonomousFunctions", "BrakeSystem", "Combustion",
                "CombustionPowertrain", "CompetitionClasses", "ControlFunctions", "CoolingAndLubrication", "DevelopmentType",
                "DynamicTests", "ElectricDrive", "ImpactStructures", "Indicators", "Injection", "LowVoltage", "PedalBox",
                "Powertrain", "PowertrainIntegration", "ProjectGoals", "RuleSet", "ShutdownCircuit", "TechnicalInspection",
                "TractionSystemControl", "VehicleExterior");
        Set<String> reported = new java.util.TreeSet<>();
        for (String message : report.messages("R2_AbstractFeatureNotRealised")) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("Feature \"?(\\w+)").matcher(message);
            if (m.find()) {
                reported.add(m.group(1));
            }
        }
        assertEquals(new java.util.TreeSet<>(abstractWithArtefact), reported, report.summary());
    }

    @Test
    @DisplayName("T1 detects a configuration without the root feature")
    public void rootFeatureMustBeSelected() {
        changeConfiguration("EV3", c -> select(c, "KARaceIngSPL", false));
        FeatureModelConstraints.Report report = checkConfigurations();
        assertEquals(Set.of("EV3"), report.configurations("T1_RootFeatureSelected"), report.summary());
        assertEquals(List.of("\"KARaceIngSPL\" (the root feature) is not selected in configuration \"EV3\""), report.messages("T1_RootFeatureSelected"));
    }

    @Test
    @DisplayName("T2 detects a selected feature whose parent is not selected")
    public void parentMustBeSelected() {
        // H2Combustion is a child of Hydrogen, which EV3 (electric) does not select
        changeConfiguration("EV3", c -> select(c, "H2Combustion", true));
        FeatureModelConstraints.Report report = checkConfigurations();
        assertEquals(Set.of("EV3"), report.configurations("T2_SelectedFeatureHasSelectedParent"), report.summary());
        assertTrue(report.messages("T2_SelectedFeatureHasSelectedParent").contains("\"H2Combustion\" is selected in configuration \"EV3\", but its parent feature is not"),
                report.messages("T2_SelectedFeatureHasSelectedParent").toString());
    }

    @Test
    @DisplayName("T3 detects a missing feature of a mandatory group")
    public void mandatoryChildMustBeSelected() {
        // HydraulicBrakes is mandatory below BrakeSystem; the violation names the missing feature
        changeConfiguration("EV3", c -> select(c, "HydraulicBrakes", false));
        FeatureModelConstraints.Report report = checkConfigurations();
        assertEquals(Set.of("EV3"), report.configurations("T3_MandatoryChildrenSelected"), report.summary());
        assertTrue(report.messages("T3_MandatoryChildrenSelected").stream().anyMatch(m -> m.startsWith("\"HydraulicBrakes\"") && m.contains("configuration \"EV3\"")),
                report.summary());
    }

    @Test
    @DisplayName("T4 detects two selected alternatives")
    public void alternativesExcludeEachOther() {
        // RuleSet = FS2019 | FS2025; EV3 uses FS2025
        changeConfiguration("EV3", c -> select(c, "FS2019", true));
        FeatureModelConstraints.Report report = checkConfigurations();
        assertEquals(Set.of("EV3"), report.configurations("T4_AlternativeExactlyOne"), report.summary());
        assertTrue(report.messages("T4_AlternativeExactlyOne").stream().anyMatch(m -> m.startsWith("\"RuleSet\"")), report.summary());
        // the cross-tree constraints that depend on the rule set are violated as well (e.g. C001 ForwardEdgeRadius <=> FS2025 holds,
        // but the FS2019-only features are missing)
        assertFalse(report.valid());
    }

    @Test
    @DisplayName("T5 detects an or-group without selected feature")
    public void orGroupNeedsOneFeature() {
        answerNewElementForFeature("RimSizeTen", "Assembly");
        answerNewElementForFeature("RimSizeThirteen", "Assembly");
        // 2026-12-17: answers to the dialogs that no answer of the test covered in the run of 2026-12-17 (runs/after-1)
        answerAlways("Feature of the containing element", "[FCPR] The new Block RimSizeTen in the SIM model has no feature.").derived()
                .because("Derived from the mapping: the block RimSizeTen is part of a block that realises VehicleDynamicsControl; the change introduces no feature of its own for it.");
        answerAlways("Feature of the containing element", "[FCPR] The new Block RimSizeThirteen in the SIM model has no feature.").derived()
                .because("Derived from the mapping: the block RimSizeThirteen is part of a block that realises VehicleDynamicsControl; the change introduces no feature of its own for it.");
        answerRemainingDialogsWithDefaults();
        // Wheels (selected in all cars) gets a new or-group; feature2config adds both features unselected
        changeFeatureModel(model -> addFeatures(model, "Wheels", "Or", "RimSizeTen", "RimSizeThirteen"));
        FeatureModelConstraints.Report report = checkConfigurations();
        assertTrue(report.messages("T5_OrAtLeastOne").stream().anyMatch(m -> m.startsWith("\"Wheels\"")), report.summary());
        assertEquals(Set.of("EV3", "CV2", "CV1"), report.configurations("T5_OrAtLeastOne"), "one violation per car: " + report.summary());

        changeConfiguration("EV3", c -> select(c, "RimSizeThirteen", true));
        changeConfiguration("CV2", c -> select(c, "RimSizeTen", true));
        changeConfiguration("CV1", c -> {
            select(c, "RimSizeTen", true);
            select(c, "RimSizeThirteen", true);
        });
        assertFalse(checkConfigurations().violated().contains("T5_OrAtLeastOne"), lastConfigurationCheck.summary());
    }

    @Test
    @DisplayName("T6 detects a group cardinality that is not met")
    public void groupCardinalityIsChecked() {
        answerNewElementForFeature("FrontCamera", "Assembly");
        answerNewElementForFeature("RearCamera", "Assembly");
        answerNewElementForFeature("SideCamera", "Assembly");
        // 2026-12-17: answers to the dialogs that no answer of the test covered in the run of 2026-12-17 (runs/after-1)
        answerAlways("Feature of the containing element", "[FCPR] The new Block FrontCamera in the SIM model has no feature.").derived()
                .because("Derived from the mapping: the block FrontCamera is part of a block that realises VehicleDynamicsControl; the change introduces no feature of its own for it.");
        answerAlways("Feature of the containing element", "[FCPR] The new Block RearCamera in the SIM model has no feature.").derived()
                .because("Derived from the mapping: the block RearCamera is part of a block that realises VehicleDynamicsControl; the change introduces no feature of its own for it.");
        answerAlways("Feature of the containing element", "[FCPR] The new Block SideCamera in the SIM model has no feature.").derived()
                .because("Derived from the mapping: the block SideCamera is part of a block that realises VehicleDynamicsControl; the change introduces no feature of its own for it.");
        answerRemainingDialogsWithDefaults();
        // [2..2] cameras below Wheels (UVL group cardinality)
        changeFeatureModel(model -> {
            Feature wheels = KARaceIngUtil.findFeature(model, "Wheels");
            Cardinality group = uvlFactory.eINSTANCE.createCardinality();
            group.setLower(2);
            group.setUpper(2);
            for (String name : List.of("FrontCamera", "RearCamera", "SideCamera")) {
                Feature f = uvlFactory.eINSTANCE.createFeature();
                f.setName(name);
                group.getFeature().add(f);
                f.setGroup(group);
            }
            wheels.getChildren().add(group);
        });
        FeatureModelConstraints.Report report = checkConfigurations();
        assertTrue(report.messages("T6_GroupCardinality").stream().anyMatch(m -> m.startsWith("\"Wheels\"")), report.summary());
        assertEquals(Set.of("EV3", "CV2", "CV1"), report.configurations("T6_GroupCardinality"), report.summary());
    }

    @Test
    @DisplayName("D1 and D2 detect deprecated features of a removed feature")
    public void deprecatedFeaturesAreDetected() {
        // BackfireProtection is selected in CV2 only (deprecated there, removed from EV3 and CV1); its constraint C039
        // is deleted
        // 2026-12-17: answers to the dialogs that no answer of the test covered in the run of 2026-12-17 (runs/after-1)
        answerAlways("Delete artefact", "[FCPR] The feature BackfireProtection was removed.", " in the PRJ model?").derived()
                .because("Derived from the traces: the requirements ANF-982 to ANF-986, FUN-119 and FUN-120 trace only the removed feature BackfireProtection, so they are deleted.");
        answerAlways("Keep artefact and map it to CombustionProcess", "[FCPR] The feature BackfireProtection was removed.", " in the THERMO model?").decision()
                .because("Decision: the thermal artefacts BackfireProtection and BackfireReliefAnalysis realise only the removed feature, but they are work of the THERMO engineer, who decides on deleting them; until then they stay, mapped to the parent feature.");
        answerAlways("Delete constraint", "[Constraint] The feature BackfireProtection was removed.").determined()
                .because("Determined: the constraint C039 names the removed feature and has no meaning any more; replacing the feature would change its intent.");
        answerRemainingDialogsWithDefaults();
        changeFeatureModel(model -> removeFeature(model, "BackfireProtection"));
        assertRemovedFromConfigurations("BackfireProtection", "CV2");
        FeatureModelConstraints.Report report = checkConfigurations();
        assertEquals(Set.of("CV2"), report.configurations("D1_SelectedFeatureNotDeprecated"), report.summary());
        assertTrue(report.messages("D1_SelectedFeatureNotDeprecated").stream().anyMatch(m -> m.contains("BackfireProtection")), report.summary());
        assertFalse(report.violated().contains("D2_NoUnselectedDeprecatedFeature"), report.summary());
        assertFalse(report.violated().contains("C2_ConfigurationFeatureInFeatureModel"), "C2 does not apply to deprecated features: " + report.summary());

        // the product owner of CV2 deselects the deprecated feature instead of removing it: D2
        changeConfiguration("CV2", c -> configFeature(c, "BackfireProtection").setIsSelected(false));
        FeatureModelConstraints.Report deselected = checkConfigurations();
        assertFalse(deselected.violated().contains("D1_SelectedFeatureNotDeprecated"), deselected.summary());
        assertEquals(Set.of("CV2"), deselected.configurations("D2_NoUnselectedDeprecatedFeature"), deselected.summary());

        // and then removes it: up to date again
        changeConfiguration("CV2", c -> c.getFeature().remove(configFeature(c, "BackfireProtection")));
        FeatureModelConstraints.Report after = checkConfigurations();
        assertFalse(after.violated().contains("D1_SelectedFeatureNotDeprecated"), after.summary());
        assertFalse(after.violated().contains("D2_NoUnselectedDeprecatedFeature"), after.summary());
    }

    @Test
    @DisplayName("C1 and C2 detect configuration features that do not match the feature model")
    public void configurationsMatchTheFeatureModel() {
        changeConfiguration("CV1", c -> configFeature(c, "WetTyres").setName("RainTyres"));
        FeatureModelConstraints.Report report = checkConfigurations();
        assertTrue(report.messages("C1_FeatureInEveryConfiguration").stream().anyMatch(m -> m.contains("WetTyres")), report.summary());
        assertTrue(report.messages("C2_ConfigurationFeatureInFeatureModel").stream().anyMatch(m -> m.contains("RainTyres")), report.summary());
        assertEquals(Set.of("CV1"), report.configurations("C2_ConfigurationFeatureInFeatureModel"), report.summary());
    }

    @Test
    @DisplayName("A generated cross-tree constraint detects a violating configuration")
    public void crossTreeConstraintIsChecked() {
        // C004: AutonomousBrakeHardware <=> Driverless. CV1 is not driverless; selecting Driverless alone is a valid tree
        // (Driverless is optional) but violates C004
        changeConfiguration("CV1", c -> select(c, "Driverless", true));
        FeatureModelConstraints.Report report = checkConfigurations();
        assertTrue(report.violated().contains("C004"), report.summary());
        assertEquals(List.of("Configuration \"CV1\" violates C004: AutonomousBrakeHardware <=> Driverless"), report.messages("C004"));
        assertFalse(report.violated().stream().anyMatch(n -> n.startsWith("T")), "the tree is still valid: " + report.summary());
    }

    @Test
    @DisplayName("C3 detects configurations that cannot be told apart by their name")
    public void configurationNamesAreUnique() {
        changeConfiguration("CV2", c -> c.setName("EV3"));
        FeatureModelConstraints.Report report = checkConfigurations();
        assertEquals(2, report.count("C3_ConfigurationNameUnique"), "both configurations named EV3: " + report.summary());
        assertEquals(Set.of("EV3"), report.configurations("C3_ConfigurationNameUnique"), report.summary());
    }
}
