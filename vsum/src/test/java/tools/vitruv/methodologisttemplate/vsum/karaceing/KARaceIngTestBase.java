package tools.vitruv.methodologisttemplate.vsum.karaceing;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.TestInfo;

import UVLPackage.Feature;
import UVLPackage.Group;
import UVLPackage.UVLModel;
import UVLPackage.uvlFactory;
import configurationPackage.Configuration;
import configurationPackage.ConfigurationModel;
import tools.vitruv.change.composite.description.PropagatedChange;
import tools.vitruv.change.composite.description.VitruviusChange;
import tools.vitruv.change.composite.propagation.ChangePropagationListener;
import tools.vitruv.change.correspondence.view.EditableCorrespondenceModelView;
import tools.vitruv.change.testutils.TestUserInteraction;
import tools.vitruv.dsls.reactions.runtime.correspondence.CorrespondenceFactory;
import tools.vitruv.dsls.reactions.runtime.correspondence.ReactionsCorrespondence;
import tools.vitruv.framework.views.CommittableView;
import tools.vitruv.framework.views.View;
import tools.vitruv.framework.views.ViewTypeFactory;
import tools.vitruv.framework.vsum.internal.InternalVirtualModel;
import tools.vitruv.methodologisttemplate.consistency.karaceing.KARaceIngUtil;

/**
 * Helpers of the KA-RaceIng scenario tests. Every test class opens the initial state of the product
 * line in its own {@code @BeforeEach} method with {@link #openInitialState(Path)}: the persisted VSUM in
 * {@code src/test/resources/initialstate} is copied into the temporary folder of the test and opened with
 * all KA-RaceIng consistency preservation rules (see {@link InitialStateLoader}). The helpers change
 * models through views, script the answers to the dialogs of the reactions, and inspect the VSUM
 * (models and correspondences).
 *
 * <p>Dialog answers are matched by message text. Every test first registers the answers that matter
 * for its scenario and then calls {@link #answerRemainingDialogsWithDefaults()}, which answers all other
 * dialogs conservatively (keep artefacts and features, no new features; a new artefact is mapped to the
 * features of the element it overlaps with or to the feature of its containing element).
 *
 * <p>After every test the rule "every artefact corresponds to a feature" is checked on the resulting state.
 */
public abstract class KARaceIngTestBase {

    protected static final String NEW = "New";
    protected static final String EXISTING = "Existing";

    /**
     * If this system property is set (e.g. {@code -Dkaraceing.snapshotDir=target/snapshots}), the VSUM state
     * each test leaves behind is copied to {@code <dir>/<TestClass>.<method>} (used to visualise how the
     * scenarios change the initial state; see karaceing-generator/diagrams). Off by default.
     */
    public static final String SNAPSHOT_PROPERTY = "karaceing.snapshotDir";

    /**
     * The kind of rules the VSUM is opened without (ablation, see {@link AblationTest}); null (the default): all rules.
     * Set before {@link #openInitialState(Path)}.
     */
    KARaceIngChangePropagationSpecifications.RuleKind switchedOff;
    /** Number of changes the test has committed so far ({@link #change}); the ablation compares it with the full run. */
    int committedChanges;

    protected TestUserInteraction userInteraction;
    protected InternalVirtualModel vsum;
    private Path storageFolder;
    private final List<String> propagationLog = new ArrayList<>();
    private java.util.Map<String, String> correspondencesBefore;
    /** All notifications shown so far (messages "[Notify → role] ..."), and those of the running propagation. */
    protected final List<String> notifications = new ArrayList<>();
    private final List<String> notificationsOfPropagation = new ArrayList<>();

    /**
     * Opens the initial state: copies the persisted VSUM (models, vsum/models.models, vsum/uuid.uuid,
     * vsum/correspondences.correspondence) into the given folder and creates the VSUM on it with
     * {@link KARaceIngChangePropagationSpecifications#all()} (without the rules of {@link #switchedOff} in the ablation).
     */
    protected void openInitialState(Path storageFolder) {
        this.storageFolder = storageFolder;
        userInteraction = new TestUserInteraction();
        constraintStore = ConstraintStore.create(storageFolder);
        vsum = InitialStateLoader.load(storageFolder, KARaceIngChangePropagationSpecifications.allExcept(switchedOff), userInteraction, message -> {
            notifications.add(message);
            notificationsOfPropagation.add(message);
        });
        // scenarios 2 and 5 add and remove constraints as changes of the UVL model (constraint CPRs regenerate the store)
        constraintStore.attach(this::changeFeatureModel);
        if (snapshotsEnabled()) {
            vsum.addChangePropagationListener(new ChangePropagationListener() {
                @Override
                public void startedChangePropagation(VitruviusChange<tools.vitruv.change.atomic.uuid.Uuid> change) {
                    // the VSUM was saved after the previous propagation: the persisted correspondences are the current ones
                    correspondencesBefore = PropagationLog.correspondences(vsum);
                    notificationsOfPropagation.clear();
                }

                @Override
                public void finishedChangePropagation(Iterable<PropagatedChange> changes) {
                    // the VSUM is saved before this callback: the persisted correspondences include this propagation
                    propagationLog.add(PropagationLog.step(changes, correspondencesBefore, PropagationLog.correspondences(vsum),
                            new ArrayList<>(notificationsOfPropagation)));
                }
            });
        }
    }

    private static boolean snapshotsEnabled() {
        String dir = System.getProperty(SNAPSHOT_PROPERTY);
        return dir != null && !dir.isBlank();
    }

    /** Elements that do not represent anything on their own (value objects); all other model elements are artefacts. */
    protected static final java.util.Set<String> VALUE_OBJECTS = java.util.Set.of("Material", "LineSegment", "Circle", "Vector2",
            "Constraint", "Parameter", "TestStep", "CarValue", "ItemType", "ParameterDefinition", "StringParameterValue",
            "DoubleParameterValue", "IntegerParameterValue", "BoolParameterValue", "Pin", "BusSignalMapping", "IdentifierReference",
            "LibraryLinkReference");

    /** Artefacts of the solution-space models that do not correspond to a feature (tag ""); the rule says: none. */
    protected List<String> artefactsWithoutFeature() {
        List<String> without = new ArrayList<>();
        for (String file : InitialStateLoader.MODEL_FILES) {
            if (file.equals("karaceing.uvl") || file.equals("karaceing.config")) {
                continue;
            }
            EObject root = inVsum(file, null);
            List<EObject> all = new ArrayList<>(List.of(root));
            root.eAllContents().forEachRemaining(all::add);
            for (EObject o : all) {
                // 2026-12-14 (decision of Fabian): requirements are no domain model; they trace to features (tag "trace")
                if (!VALUE_OBJECTS.contains(o.eClass().getName()) && !"Requirement".equals(o.eClass().getName())
                        && correspondences().getCorrespondingEObjects(o, "").stream().noneMatch(Feature.class::isInstance)) {
                    without.add(file + ": " + KARaceIngUtil.nameOf(o) + " : " + o.eClass().getName());
                }
            }
        }
        return without;
    }

    /**
     * System property to switch off the VitruvOCL check of the configurations after every test
     * ({@code -Dkaraceing.ocl=false}); on by default.
     */
    public static final String OCL_PROPERTY = "karaceing.ocl";

    /** The result of the last VitruvOCL check of the configurations (see {@link #checkConfigurations()}). */
    protected FeatureModelConstraints.Report lastConfigurationCheck;

    /**
     * Checks the configurations of the VSUM against the feature model with VitruvOCL (tree structure and cross-tree
     * constraints, see {@link FeatureModelConstraints}).
     */
    protected FeatureModelConstraints.Report checkConfigurations() {
        lastConfigurationCheck = FeatureModelConstraints.check(vsum, constraintStore.files());
        return lastConfigurationCheck;
    }

    /**
     * The constraint store of this VSUM: the VitruvOCL files of the feature model in the storage folder. Scenarios 2 and
     * 5 add and remove cross-tree constraints in the UVL model; the constraint CPRs generate the store again.
     */
    protected ConstraintStore constraintStore;

    /** Checks recorded by a scenario (label -> report), written to the snapshot with the constraint changes. */
    private final List<String[]> recordedChecks = new ArrayList<>();

    /** Checks the configurations and records the result under the label (shown in the explorer). */
    protected FeatureModelConstraints.Report checkAndRecord(String label) {
        FeatureModelConstraints.Report report = checkConfigurations();
        recordedChecks.add(new String[] { label, report.toJson() });
        System.out.println("[VitruvOCL] " + label + ": " + report.summary());
        return report;
    }

    private static boolean oclEnabled() {
        return !"false".equalsIgnoreCase(System.getProperty(OCL_PROPERTY, "true"));
    }

    @AfterEach
    void disposeVsum(TestInfo testInfo) {
        if (vsum != null) {
            // the rule must hold after every evolution step: every artefact corresponds to a feature
            List<String> without = artefactsWithoutFeature();
            // the configurations are checked against the feature model after every evolution step and the result
            // is recorded (it is asserted by the tests that expect a certain result)
            if (oclEnabled()) {
                FeatureModelConstraints.Report report = checkConfigurations();
                System.out.println("[VitruvOCL] " + testInfo.getDisplayName() + ": " + report.summary());
            }
            vsum.dispose();
            org.junit.jupiter.api.Assertions.assertTrue(without.isEmpty(), "artefacts without feature after the test: " + without);
            if (snapshotsEnabled()) {
                Path target = Path.of(System.getProperty(SNAPSHOT_PROPERTY), getClass().getSimpleName() + "." + testInfo.getTestMethod().get().getName());
                copyFolder(storageFolder, target);
                try {
                    Files.writeString(target.resolve("propagation.json"), "[" + String.join(",\n", propagationLog) + "]");
                    Files.writeString(target.resolve("decisions.json"), "[" + String.join(",\n", decisions) + "]");
                    Files.writeString(target.resolve("unscripted.json"), "[" + new java.util.LinkedHashSet<>(unscriptedDialogs).stream()
                            .map(ConstraintStore::json).collect(Collectors.joining(",\n")) + "]");
                    if (lastConfigurationCheck != null) {
                        Files.writeString(target.resolve("ocl.json"), lastConfigurationCheck.toJson());
                    }
                    if (!constraintStore.changes().isEmpty() || !recordedChecks.isEmpty()) {
                        Files.writeString(target.resolve("constraints.json"), "{\"changes\":" + constraintStore.changesJson() + ",\"checks\":["
                                + recordedChecks.stream().map(c -> "{\"label\":" + ConstraintStore.json(c[0]) + ",\"report\":" + c[1] + "}")
                                        .collect(Collectors.joining(",")) + "]}");
                    }
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }
    }

    private static void copyFolder(Path source, Path target) {
        try (var paths = Files.walk(source)) {
            for (Path p : (Iterable<Path>) paths::iterator) {
                Path t = target.resolve(source.relativize(p).toString());
                if (Files.isDirectory(p)) {
                    Files.createDirectories(t);
                } else {
                    Files.copy(p, t, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ------------------------------------------------------------------ views

    /** Creates a view on the roots of the given types. */
    protected View view(Collection<Class<?>> rootTypes) {
        var selector = vsum.createSelector(ViewTypeFactory.createIdentityMappingViewType("default"));
        selector.getSelectableElements().stream()
                .filter(element -> rootTypes.stream().anyMatch(type -> type.isInstance(element)))
                .forEach(element -> selector.setSelected(element, true));
        return selector.createView();
    }

    /** Changes models of the given root types in one view; the changes are recorded and propagated on commit. */
    protected void change(Collection<Class<?>> rootTypes, Consumer<CommittableView> modification) {
        committedChanges++;
        CommittableView view = view(rootTypes).withChangeRecordingTrait();
        modification.accept(view);
        view.commitChanges();
        try {
            view.close();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Reads from a fresh view on the roots of the given types. */
    protected <T> T read(Collection<Class<?>> rootTypes, Function<View, T> reader) {
        View view = view(rootTypes);
        try {
            return reader.apply(view);
        } finally {
            try {
                view.close();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** The root of the given type whose name (or id / instanceName) is the given one, e.g. the CAD document "DES". */
    protected static <T extends EObject> T root(View view, Class<T> type, String name) {
        return view.getRootObjects(type).stream()
                .filter(root -> name == null || name.equals(InitialStateLoader.nameOf(root)))
                .findFirst().orElseThrow(() -> new AssertionError("No root " + type.getSimpleName() + " named " + name));
    }

    protected static <T extends EObject> T root(View view, Class<T> type) {
        return root(view, type, null);
    }

    /** The element with the given name below the given element (or null). */
    @SuppressWarnings("unchecked")
    protected static <T extends EObject> T find(EObject container, String name) {
        return (T) InitialStateLoader.findByName(container, name);
    }

    /** The element with the given name below the given element; fails if it does not exist. */
    protected static <T extends EObject> T get(EObject container, String name) {
        T found = find(container, name);
        assertNotNull(found, "expected element " + name + " below " + InitialStateLoader.nameOf(container));
        return found;
    }

    protected static List<String> childNames(EObject element) {
        return element.eContents().stream().map(InitialStateLoader::nameOf).collect(Collectors.toList());
    }

    // ------------------------------------------------------------------ feature model changes

    protected void changeFeatureModel(Consumer<UVLModel> modification) {
        change(List.of(UVLModel.class), view -> modification.accept(root(view, UVLModel.class)));
    }

    /** Adds the features in a new group of the given kind (Mandatory, Optional, Alternative, Or) below the parent. */
    protected static List<Feature> addFeatures(UVLModel model, String parentName, String groupKind, String... names) {
        Feature parent = KARaceIngUtil.findFeature(model, parentName);
        assertNotNull(parent, "parent feature " + parentName);
        Group group = switch (groupKind) {
            case "Mandatory" -> uvlFactory.eINSTANCE.createMandatory();
            case "Optional" -> uvlFactory.eINSTANCE.createOptional();
            case "Alternative" -> uvlFactory.eINSTANCE.createAlternative();
            case "Or" -> uvlFactory.eINSTANCE.createOr();
            default -> throw new IllegalArgumentException(groupKind);
        };
        List<Feature> features = new ArrayList<>();
        for (String name : names) {
            Feature feature = uvlFactory.eINSTANCE.createFeature();
            feature.setName(name);
            group.getFeature().add(feature);
            feature.setGroup(group);
            features.add(feature);
        }
        parent.getChildren().add(group);
        return features;
    }

    /** Adds the feature to an existing group of the parent (the n-th group). */
    protected static Feature addFeatureToGroup(UVLModel model, String parentName, int groupIndex, String name) {
        Feature parent = KARaceIngUtil.findFeature(model, parentName);
        Group group = parent.getChildren().get(groupIndex);
        Feature feature = uvlFactory.eINSTANCE.createFeature();
        feature.setName(name);
        group.getFeature().add(feature);
        feature.setGroup(group);
        return feature;
    }

    /**
     * Removes a feature (and the features below it) from its group. The group itself stays (possibly
     * empty), so that the reactions can still determine the parent feature of the removed feature.
     */
    protected static void removeFeature(UVLModel model, String name) {
        Feature feature = KARaceIngUtil.findFeature(model, name);
        assertNotNull(feature, "feature to remove " + name);
        Group group = (Group) feature.eContainer();
        group.getFeature().remove(feature);
    }

    // ------------------------------------------------------------------ configurations

    /** The configuration of the car (configurations are named after their car: EV3, CV2, CV1). */
    protected Configuration configuration(View view, String car) {
        return root(view, ConfigurationModel.class).getConfiguration().stream().filter(c -> car.equals(c.getName())).findFirst()
                .orElseThrow(() -> new AssertionError("no configuration " + car));
    }

    protected Configuration readConfiguration(String name) {
        return read(List.of(ConfigurationModel.class), view -> EcoreUtil.copy(configuration(view, name)));
    }

    /**
     * The new feature has been added to the configuration of the car (by feature2config) and is not selected.
     * Whether the product is still valid is not checked here (VitruvOCL).
     */
    protected void assertAddedUnselected(String car, String feature) {
        configurationPackage.Feature configFeature = configFeature(readConfiguration(car), feature);
        org.junit.jupiter.api.Assertions.assertNotNull(configFeature, feature + " added to the configuration of " + car);
        org.junit.jupiter.api.Assertions.assertFalse(configFeature.isIsSelected(), feature + " not selected in " + car);
    }

    /** Selects or deselects features in the configuration of the car (one change; the configurations have no reactions). */
    protected void setSelected(String car, java.util.Map<String, Boolean> selection) {
        change(List.of(ConfigurationModel.class), view -> {
            Configuration configuration = configuration(view, car);
            selection.forEach((feature, selected) -> {
                configurationPackage.Feature f = configFeature(configuration, feature);
                assertNotNull(f, feature + " in the configuration of " + car);
                f.setIsSelected(selected);
            });
        });
    }

    /**
     * The feature was removed from the feature model and the car selected it: the removal ConfigCPR kept its
     * configuration feature (still selected) and marked it as deprecated.
     */
    protected void assertDeprecated(String car, String feature) {
        configurationPackage.Feature configFeature = configFeature(readConfiguration(car), feature);
        org.junit.jupiter.api.Assertions.assertNotNull(configFeature, feature + " kept in the configuration of " + car);
        org.junit.jupiter.api.Assertions.assertTrue(configFeature.isIsSelected(), feature + " still selected in " + car);
        org.junit.jupiter.api.Assertions.assertTrue(configFeature.isIsDeprecated(), feature + " deprecated in " + car);
    }

    /**
     * The feature was removed from the feature model: it is deprecated in the configurations of the cars that
     * selected it and removed from the configurations of the other cars (EV3, CV2, CV1).
     */
    protected void assertRemovedFromConfigurations(String feature, String... carsThatSelectedIt) {
        List<String> selecting = List.of(carsThatSelectedIt);
        for (String car : List.of("EV3", "CV2", "CV1")) {
            if (selecting.contains(car)) {
                assertDeprecated(car, feature);
            } else {
                org.junit.jupiter.api.Assertions.assertNull(configFeature(readConfiguration(car), feature),
                        feature + " (not selected) removed from the configuration of " + car);
            }
        }
    }

    protected static configurationPackage.Feature configFeature(Configuration configuration, String name) {
        return configuration.getFeature().stream().filter(f -> name.equals(f.getName())).findFirst().orElse(null);
    }

    // ------------------------------------------------------------------ correspondences

    protected EditableCorrespondenceModelView<ReactionsCorrespondence> correspondences() {
        return vsum.getCorrespondenceModel()
                .getEditableView(ReactionsCorrespondence.class, CorrespondenceFactory.eINSTANCE::createReactionsCorrespondence);
    }

    /** The element in the VSUM (not a view copy) with the given name in the given model file. */
    protected EObject inVsum(String file, String name) {
        for (var resource : vsum.getViewSourceModels()) {
            if (resource.getURI().lastSegment().equals(file) && !resource.getContents().isEmpty()) {
                EObject root = resource.getContents().get(0);
                return name == null || name.equals(InitialStateLoader.nameOf(root)) ? root : InitialStateLoader.findByName(root, name);
            }
        }
        return null;
    }

    /** Names of the elements in the given model that correspond to the element (with the given tag, null = any). */
    protected List<String> correspondingNames(String file, String name, String tag, String targetFile) {
        EObject element = inVsum(file, name);
        assertNotNull(element, "element " + name + " in " + file);
        return correspondences().getCorrespondingEObjects(element, tag).stream()
                .filter(o -> targetFile == null || (o.eResource() != null && o.eResource().getURI().lastSegment().equals(targetFile)))
                .map(InitialStateLoader::nameOf)
                .collect(Collectors.toList());
    }

    /** Names of the features corresponding to the element of the given model. */
    protected List<String> featuresOf(String file, String name) {
        return correspondingNames(file, name, null, "karaceing.uvl");
    }

    /** Names of the artefacts in the given model that realise the feature. */
    protected List<String> artefactsOf(String featureName, String targetFile) {
        return correspondingNames("karaceing.uvl", featureName, "", targetFile);
    }

    // ------------------------------------------------------------------ dialogs

    /**
     * A scripted answer to one or more dialogs of the consistency rules. {@link #because(String)} records why the
     * stakeholder who is asked chooses this answer; the rationale is written to the snapshot ({@code decisions.json})
     * and shown with the dialog in the explorer.
     */
    protected final class Decision {
        private final List<String[]> rules = new ArrayList<>();
        private boolean isDefault;
        /** scripted (the test's own answer), derived (from the data), determined (by the rules), decision (an engineer's). */
        private String basis = "scripted";

        private Decision rule(String choice, boolean prefix, String... fragments) {
            rules.add(new String[] { choice, Boolean.toString(prefix), String.join("\u0001", fragments) });
            return this;
        }

        /** The answer follows from the data of the V-SUM (mapping, traces, feature model, configurations). */
        public Decision derived() {
            basis = "derived";
            return this;
        }

        /** The rules leave no real choice. */
        public Decision determined() {
            basis = "determined";
            return this;
        }

        /** A documented decision of the engineer who is asked. */
        public Decision decision() {
            basis = "decision";
            isDefault = true;
            return this;
        }

        /** Records the rationale of the stakeholder for this answer. */
        public Decision because(String rationale) {
            for (String[] r : rules) {
                decisions.add("{\"choice\":" + ConstraintStore.json(r[0]) + ",\"prefix\":" + r[1] + ",\"fragments\":["
                        + java.util.Arrays.stream(r[2].split("\u0001")).map(ConstraintStore::json).collect(Collectors.joining(","))
                        + "],\"rationale\":" + ConstraintStore.json(rationale) + ",\"default\":" + isDefault
                        + ",\"basis\":" + ConstraintStore.json(basis) + "}");
            }
            return this;
        }
    }

    /** The rationales of the scripted answers (JSON objects), in the order they were scripted. */
    private final List<String> decisions = new ArrayList<>();

    /**
     * 2026-12-17: the answers belong to the test cases, as in the x-PPU (where they follow from the published models, not
     * from the state of the V-SUM when the dialog comes up). The handlers of {@link #answerRemainingDialogsWithDefaults()}
     * only catch what a test does not script: every dialog they answer is listed here (snapshot: unscripted.json, and on
     * the console); with -D{@value #STRICT_PROPERTY}=true such a dialog fails the test.
     */
    public static final String STRICT_PROPERTY = "karaceing.strictAnswers";
    private final List<String> unscriptedDialogs = new ArrayList<>();
    /** true while answerRemainingDialogsWithDefaults registers its handlers. */
    private boolean registeringFallback;

    /** The condition of a handler: the message contains all fragments; for a fallback handler the dialog is recorded. */
    private boolean matches(String message, boolean fallback, String... fragments) {
        if (!containsAll(message, fragments)) {
            return false;
        }
        if (fallback) {
            unscriptedDialogs.add(message);
            System.out.println("[unscripted dialog] " + message);
            if (Boolean.getBoolean(STRICT_PROPERTY)) {
                throw new AssertionError("no answer in the test case for the dialog: " + message);
            }
        }
        return true;
    }

    /** Answers the next dialog whose message contains all given fragments with the given choice. */
    protected Decision answer(String choice, String... messageFragments) {
        final boolean fallback = registeringFallback;
        userInteraction.onMultipleChoiceSingleSelection(d -> matches(d.getMessage(), fallback, messageFragments)).respondWith(choice);
        return new Decision().rule(choice, false, messageFragments);
    }

    /** Answers every dialog whose message contains all given fragments with the given choice. */
    protected Decision answerAlways(String choice, String... messageFragments) {
        final boolean fallback = registeringFallback;
        userInteraction.onMultipleChoiceSingleSelection(d -> matches(d.getMessage(), fallback, messageFragments)).always().respondWith(choice);
        return new Decision().rule(choice, false, messageFragments);
    }

    /** Pattern dialogs of the Feature CPRs for a new feature: map to a new element of the given class. */
    protected Decision answerNewElementForFeature(String feature, String elementClass) {
        answer(NEW, "map the new feature " + feature + " to an existing element");
        answer(elementClass, "to be correspondent to the feature " + feature + "?");
        return new Decision().rule(NEW, false, "map the new feature " + feature + " to an existing element")
                .rule(elementClass, false, "to be correspondent to the feature " + feature + "?");
    }

    /** Pattern dialogs of the Feature CPRs for a new feature: map to the existing element with the given name. */
    protected Decision answerExistingElementForFeature(String feature, String elementName) {
        answer(EXISTING, "map the new feature " + feature + " to an existing element");
        answer(elementName, "do you want to map the new feature " + feature + "?");
        return new Decision().rule(EXISTING, false, "map the new feature " + feature + " to an existing element")
                .rule(elementName, false, "do you want to map the new feature " + feature + "?");
    }

    /**
     * Answers every matching dialog with the one of the given choices that it offers (2026-12-17). For dialogs with the
     * same message in several domains, e.g. "Below which feature should the new group of the new feature X be created?"
     * for a device and its Simulink block, whose choices come from different subtrees; a one-time answer would go to
     * whichever of them comes first.
     */
    protected Decision answerAlwaysOneOf(List<String> choices, String... messageFragments) {
        final boolean fallback = registeringFallback;
        userInteraction.onMultipleChoiceSingleSelection(d -> matches(d.getMessage(), fallback, messageFragments)).always()
                .respondWithChoiceMatching(choices::contains);
        Decision decision = new Decision();
        for (String choice : choices) {
            decision.rule(choice, false, messageFragments);
        }
        return decision;
    }

    /** Answers every matching dialog with its first choice; the label names that choice for the rationale. */
    protected Decision answerAlwaysFirst(String label, String... messageFragments) {
        final boolean fallback = registeringFallback;
        userInteraction.onMultipleChoiceSingleSelection(d -> matches(d.getMessage(), fallback, messageFragments)).always()
                .respondWithChoiceAt(0);
        return new Decision().rule(label, false, messageFragments);
    }

    /** Answers all matching dialogs with the first choice that starts with the given prefix. */
    protected Decision answerAlwaysStartingWith(String choicePrefix, String... messageFragments) {
        final boolean fallback = registeringFallback;
        userInteraction.onMultipleChoiceSingleSelection(d -> matches(d.getMessage(), fallback, messageFragments)).always()
                .respondWithChoiceMatching(choice -> choice.startsWith(choicePrefix));
        return new Decision().rule(choicePrefix, true, messageFragments);
    }

    /**
     * DRAFT (AI-written, Claude, 2026-12-16, decisions of Fabian): the answers to all dialogs that the test does not
     * script itself, derived from the data of the V-SUM when the dialog is asked instead of fixed defaults. Each answer
     * records its basis: <em>determined</em> (the rules leave no real choice), <em>derived</em> (computed from the
     * mapping, the traces, the feature model or the configurations), or <em>decision</em> (a documented engineer's
     * decision). A dialog that no rule covers fails the test. Scripted answers take precedence (registered first).
     * The method keeps its old name, so the tests need no change.
     */
    protected void answerRemainingDialogsWithDefaults() {
        registeringFallback = true;
        try {
            registerFallbackAnswers();
        } finally {
            registeringFallback = false;
        }
    }

    private void registerFallbackAnswers() {
        // 1 a 1:1 counterpart realises the same variability as its partner (since 2026-12-17 only the BOM and the brake
        // specification offer the features of an overlapping element)
        basis("derived", answerDerived(this::overlapOrContaining, "[FCPR] The new", "It overlaps with"))
                .because("Derived from the correspondences: a counterpart (BOM item, brake component) gets the features of "
                        + "an overlapping element that has features; if no overlapping element has a feature yet, the new "
                        + "element belongs to the variability of its container and gets the feature of the containing element.");
        // 2 a new part of an existing artefact: the features that realise its container
        basis("derived", answerAlways("Feature of the containing element", "[FCPR] The new"))
                .because("Derived from the mapping: the new element is part of an artefact that realises this feature, and the "
                        + "change's requirement introduces no feature of its own for it.");
        // 6 removed feature: requirements traced only to it are deleted, models are kept (decision of Fabian)
        basis("derived", answerAlways("Delete artefact", "[FCPR] The feature", "was removed", " in the PRJ model?"))
                .because("Derived from the traces: the requirement traces only the removed feature (the rule asks only then), "
                        + "so it has no purpose any more and is deleted.");
        basis("decision", answerAlwaysStartingWith("Keep artefact and map it to", "[FCPR] The feature", "was removed"))
                .because("Decision: the model element realises only the removed feature, but it is work of its domain's "
                        + "engineer, who decides on deleting it; until then it stays, mapped to the parent feature.");
        // 7 feature without realisation: removed unless a car selects it or a requirement traces it
        basis("derived", answerDerived(this::keepOrRemove, "[FCPR] The feature", "has no realisation"))
                .because("Derived from the configurations and traces: the feature is kept if a car selects it or a "
                        + "requirement traces it, else removed.");
        // 4 new or existing group: the existing group of the derived kind below the containing feature
        basis("derived", answerDerived(this::newOrExistingGroup, "[FCPR] Should the new feature"))
                .because("Derived from the feature model: the new feature joins an existing group of the kind derived below "
                        + "(rule 3) under the containing feature; if there is none, it gets a new group.");
        basis("derived", answerDerived(this::existingGroup, "[FCPR] To which existing group should the new feature"))
                .because("Derived from the feature model: the group of the derived kind below the containing feature.");
        // 5 the new group goes below the feature of the containing element
        basis("determined", answerAlwaysFirst("Feature of the containing element", "[FCPR] Below which feature should the new group"))
                .because("Determined by containment: the new element is part of the containing element, so its feature goes "
                        + "below that element's feature.");
        // 3 group kind: the variation type of the partner's feature (decision of Fabian)
        basis("derived", answerDerived(this::groupKind, "[FCPR] In which kind of group below"))
                .because("Derived from the feature model: the new feature gets the variation type of the feature of the element "
                        + "it was created for (mandatory stays mandatory, every other kind becomes optional); VitruvOCL reports "
                        + "cars that a new mandatory feature makes invalid.");
        // 8 a constraint over a removed feature is deleted
        basis("determined", answerAlways("Delete constraint", "[Constraint] The feature", "was removed"))
                .because("Determined: a constraint over a removed feature has no meaning any more; replacing the feature would "
                        + "change the constraint's intent.");
    }

    private Decision basis(String basis, Decision decision) {
        decision.basis = basis;
        decision.isDefault = "decision".equals(basis);
        return decision;
    }

    /** The message of the dialog that a derived answer is being computed for. */
    private String askedMessage;
    private final java.util.Map<String, String> derivedAnswers = new java.util.HashMap<>();
    /** placement of a new feature (rule 4): feature -&gt; containing feature, for the follow-up dialog. */
    private final java.util.Map<String, String> placementParent = new java.util.HashMap<>();

    /** Answers every matching dialog with the choice that starts with what the chooser derives from the message. */
    private Decision answerDerived(java.util.function.Function<String, String> chooser, String... messageFragments) {
        final boolean fallback = registeringFallback;
        userInteraction.onMultipleChoiceSingleSelection(d -> {
            if (matches(d.getMessage(), fallback, messageFragments)) {
                askedMessage = d.getMessage();
                return true;
            }
            return false;
        }).always().respondWithChoiceMatching(choice -> {
            String wanted = derivedAnswers.computeIfAbsent(askedMessage, chooser);
            return choice.startsWith(wanted);
        });
        return new Decision().rule("(derived)", true, messageFragments);
    }

    private static String group(String message, String regex, int index) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(regex).matcher(message);
        if (!m.find()) {
            throw new AssertionError("no rule for the dialog: " + message);
        }
        return m.group(index);
    }

    /** Rule 1: the features of an overlapping element that has features, else the feature of the containing element. */
    private String overlapOrContaining(String message) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[FCPR\\] The new (\\S+) (\\S+) in the (.+?) model has no feature")
                .matcher(message);
        if (!m.find()) {
            throw new AssertionError("no rule for the dialog: " + message);
        }
        EObject artefact = null;
        for (var resource : vsum.getViewSourceModels()) {
            if (resource.getContents().isEmpty()) {
                continue;
            }
            EObject root = resource.getContents().get(0);
            if (m.group(3).equals(KARaceIngUtil.nameOf(root))) {
                artefact = m.group(2).equals(KARaceIngUtil.nameOf(root)) ? root : InitialStateLoader.findByName(root, m.group(2));
                if (artefact != null) {
                    break;
                }
            }
        }
        if (artefact == null) {
            throw new AssertionError("no rule for the dialog (no element " + m.group(2) + " in " + m.group(3) + "): " + message);
        }
        // in a fixed order (the correspondences come from a HashSet), 2026-12-17
        for (EObject partner : KARaceIngUtil.alive(correspondences().getCorrespondingEObjects(artefact, null))) {
            if (partner instanceof Feature || partner.eResource() == null || partner.eResource().getContents().isEmpty()) {
                continue;
            }
            boolean hasFeature = correspondences().getCorrespondingEObjects(partner, null).stream()
                    .anyMatch(o -> o instanceof Feature f && f.eContainer() != null);
            if (hasFeature) {
                return "Features of the overlapping element " + KARaceIngUtil.nameOf(partner) + " ("
                        + KARaceIngUtil.nameOf(partner.eResource().getContents().get(0)) + ")";
            }
        }
        return "Feature of the containing element";
    }

    /** Rule 7. */
    private String keepOrRemove(String message) {
        String feature = group(message, "The feature (\\S+) has no realisation", 1);
        for (String car : List.of("EV3", "CV2", "CV1")) {
            EObject configuration = inVsum("karaceing.config", car);
            if (configuration instanceof Configuration c) {
                configurationPackage.Feature f = configFeature(c, feature);
                if (f != null && f.isIsSelected()) {
                    return "Keep feature";
                }
            }
        }
        EObject f = inVsum("karaceing.uvl", feature);
        if (f != null && !correspondences().getCorrespondingEObjects(f, tools.vitruv.methodologisttemplate.consistency.karaceing.KARaceIngUtil.TRACE).isEmpty()) {
            return "Keep feature";
        }
        return "Remove feature";
    }

    /** Rule 3: the variation type of the feature of the element the new feature was created for. */
    private String groupKind(String message) {
        return kindFor(group(message, "should the new feature (\\S+) be added\\?", 1), message);
    }

    private String kindFor(String newFeature, String message) {
        EObject artefact = null;
        for (var resource : vsum.getViewSourceModels()) {
            String file = resource.getURI().lastSegment();
            if (file.endsWith(".uvl") || file.endsWith(".config") || resource.getContents().isEmpty()) {
                continue;
            }
            EObject found = InitialStateLoader.findByName(resource.getContents().get(0), newFeature);
            if (found != null) {
                artefact = found;
                break;
            }
        }
        if (artefact == null) {
            throw new AssertionError("no rule for the dialog (no element " + newFeature + "): " + message);
        }
        // the features of the element's partners (the element itself has none yet); if the name found the partner
        // (a mirrored element has the same name), its own features
        List<UVLPackage.Feature> partnerFeatures = new ArrayList<>();
        for (EObject o : correspondences().getCorrespondingEObjects(artefact, null)) {
            if (o instanceof UVLPackage.Feature feature) {
                partnerFeatures.add(feature);
            } else if (o.eResource() != null) {
                for (EObject f : correspondences().getCorrespondingEObjects(o, null)) {
                    if (f instanceof UVLPackage.Feature feature) {
                        partnerFeatures.add(feature);
                    }
                }
            }
        }
        String kind = null;
        for (UVLPackage.Feature feature : partnerFeatures) {
            if (feature.eContainer() != null) {
                kind = "Mandatory".equals(feature.eContainer().eClass().getName()) || "Mandatory".equals(kind) ? "Mandatory" : "Optional";
            }
        }
        if (kind == null) {
            throw new AssertionError("no rule for the dialog (" + newFeature + " has no partner with a feature): " + message);
        }
        return kind;
    }

    /** Rule 4. */
    private String newOrExistingGroup(String message) {
        String feature = group(message, "Should the new feature (\\S+) be added in a new group below (\\S+) or", 1);
        String containing = group(message, "Should the new feature (\\S+) be added in a new group below (\\S+) or", 2);
        String kind = kindFor(feature, message);
        EObject parent = inVsum("karaceing.uvl", containing);
        if (parent instanceof UVLPackage.Feature p) {
            for (UVLPackage.Group g : p.getChildren()) {
                if (g.eClass().getName().equals(kind)) {
                    placementParent.put(feature, containing);
                    return "Existing group";
                }
            }
        }
        return "New group";
    }

    private String existingGroup(String message) {
        String feature = group(message, "should the new feature (\\S+) be added\\?", 1);
        return kindFor(feature, message) + " group below " + placementParent.getOrDefault(feature, "") + " (";
    }

    private Decision defaultDecision(Decision decision) {
        decision.isDefault = true;
        return decision;
    }

    // ------------------------------------------------------------------ notifications

    /** The notifications addressed to the role (without the "[Notify → role] " prefix). */
    protected List<String> notificationsTo(String role) {
        String prefix = "[Notify \u2192 " + role + "] ";
        return notifications.stream().filter(n -> n.startsWith(prefix)).map(n -> n.substring(prefix.length())).collect(Collectors.toList());
    }

    /** Asserts that the role got a notification containing all fragments; returns it. */
    protected String assertNotified(String role, String... fragments) {
        return notificationsTo(role).stream().filter(n -> containsAll(n, fragments)).findFirst()
                .orElseThrow(() -> new AssertionError("no notification to " + role + " containing " + List.of(fragments) + "; got " + notificationsTo(role)));
    }

    /** Asserts that the role got no notification containing all fragments. */
    protected void assertNotNotified(String role, String... fragments) {
        notificationsTo(role).stream().filter(n -> containsAll(n, fragments)).findFirst().ifPresent(n -> {
            throw new AssertionError("unexpected notification to " + role + ": " + n);
        });
    }

    private static boolean containsAll(String message, String... fragments) {
        for (String fragment : fragments) {
            if (message == null || !message.contains(fragment)) {
                return false;
            }
        }
        return true;
    }
}
