package tools.vitruv.methodologisttemplate.vsum.karaceing;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.emf.ecore.EObject;

import UVLPackage.Constraint;
import UVLPackage.Feature;
import UVLPackage.UVLModel;
import tools.vitruv.methodologisttemplate.consistency.FeatureTreeUtil;
import tools.vitruv.methodologisttemplate.consistency.UVLConstraintsToVitruvOCL;
import tools.vitruv.methodologisttemplate.consistency.karaceing.OverlapUtil;
import tools.vitruv.methodologisttemplate.model.cad.DocumentObject;
import tools.vitruv.methodologisttemplate.consistency.karaceing.KARaceIngUtil;

/**
 * The consistency conditions of the product-line V-SUM (Definition 1) that the ablation ({@link AblationTest}) counts on the
 * state a scenario leaves behind. 2026-12-14 (evening): aligned with the x-PPU ablation (ppu-v-sum,
 * {@code vsum/.../ConsistencyConditions.java}); both report the same columns ({@link #COLUMNS}):
 * <ul>
 * <li>(i) solution space: the obligations of the overlap rules that create 1:1 counterparts without a counterpart, per rule
 * and as the rules state them: K4 CAD -&gt; BOM (a part of an assembly whose item, or the item of another part, exists has its
 * own item), K11 ELEC -&gt; BOM (the same for a device of a circuit), K10 CAD -&gt; SIM (a part of an assembly whose
 * subsystem mirrors another part has its parameter set there), K8 ELEC -&gt; SIM (the same for a device); plus, for the
 * other direction, elements that had an overlap partner before the scenario, still exist, and have none afterwards
 * (their counterpart was deleted and they were left behind). The other overlap rules only notify or derive values and
 * demand no counterpart.</li>
 * <li>(ii) problem space: the cross-tree constraints of the UVL model whose invariant in the constraint store is missing
 * or names other features than the invariant generated from the constraint now, constraints that cannot be translated or
 * name a feature that is no longer in the tree, and stored invariants without constraint.</li>
 * <li>(iii.a) R1 and R2 ({@code feature_realisation.ocl}), computed in Java (see {@link AblationTest#realisationAgreesWithVitruvOCL});
 * (iii.b) artefacts without feature (requirements exempt, decision 2026-12-14).</li>
 * <li>(iv) configurations: the violations of {@code feature_tree.ocl} and of the invariants generated from the UVL
 * constraints now (not the stored ones, which the constraint rules keep up to date).</li>
 * <li>VOCL: what the V-SUM reports from its constraint store (violations, invariants not evaluated).</li>
 * </ul>
 */
final class ConsistencyConditions {

    static final String R1 = "(iii.a) R1_ConcreteFeatureRealised";
    static final String R2 = "(iii.a) R2_AbstractFeatureNotRealised";
    static final String ARTEFACT_WITHOUT_FEATURE = "(iii.b) ArtefactHasFeature";
    static final String OVERLAP_COUNTERPART = "(i) left behind";
    static final String PROBLEM_SPACE = "(ii) ConstraintInvariant";

    /** The columns of the report, the same as in the x-PPU ablation. */
    static final List<String> COLUMNS = List.of("(i)", "(ii)", "(iii.a)", "(iii.b)", "(iv)", "VOCL violated", "VOCL not evaluated");

    private static final Pattern STORED = Pattern.compile("(?m)^context \\S+ inv (\\w+):\\n((?:[^\\n]+\\n?)*)");
    private static final Pattern FEATURE_REF = Pattern.compile("f\\.name == \"([^\"]+)\"");

    private static final Set<String> NO_DOMAIN_MODEL = Set.of("karaceing.uvl", "karaceing.config");

    private ConsistencyConditions() {
    }

    /**
     * The state of the conditions: per violated condition the number of violations (the VitruvOCL rules with the prefix
     * {@code VOCL }), the VitruvOCL rules that did not evaluate, and the violation details (at most a few per condition).
     */
    record Measurement(Map<String, Integer> violated, List<String> voclErrors, Map<String, List<String>> details,
            Map<String, Integer> columns) {

        int violations() {
            return violated.values().stream().mapToInt(Integer::intValue).sum();
        }

        int voclViolations() {
            return violated.entrySet().stream().filter(e -> e.getKey().startsWith("VOCL ")).mapToInt(Map.Entry::getValue).sum();
        }
    }

    /** The elements of the domain models that have an overlap partner (recorded before the scenario). */
    static Set<EObject> overlapped(KARaceIngTestBase test) {
        Set<EObject> result = Collections.newSetFromMap(new IdentityHashMap<>());
        for (EObject o : domainElements(test)) {
            if (!test.correspondences().getCorrespondingEObjects(o, KARaceIngUtil.OVERLAP).isEmpty()) {
                result.add(o);
            }
        }
        return result;
    }

    /** Measures all conditions on the current state of the VSUM of the test. */
    static Measurement measure(KARaceIngTestBase test, Set<EObject> overlappedBefore) {
        Map<String, Integer> violated = new LinkedHashMap<>();
        Map<String, List<String>> details = new LinkedHashMap<>();

        // (iii.a) R1 / R2
        EObject uvl = test.inVsum("karaceing.uvl", null);
        List<Feature> features = new ArrayList<>();
        uvl.eAllContents().forEachRemaining(o -> {
            if (o instanceof Feature f) {
                features.add(f);
            }
        });
        for (Feature f : features) {
            boolean realised = test.correspondences().getCorrespondingEObjects(f, null).stream().anyMatch(ConsistencyConditions::isArtefact);
            if (!f.isIsAbstract() && !realised) {
                add(violated, details, R1, f.getName());
            } else if (f.isIsAbstract() && realised && !isRootOrDomainRoot(f)) {
                add(violated, details, R2, f.getName());
            }
        }

        // (iii.b)
        for (String a : test.artefactsWithoutFeature()) {
            add(violated, details, ARTEFACT_WITHOUT_FEATURE, a);
        }

        // (i) overlap obligations of the rules that create counterparts, and counterparts left behind
        int overlap = obligations(test, violated, details);
        for (EObject o : overlappedBefore) {
            if (KARaceIngUtil.isAlive(o) && test.correspondences().getCorrespondingEObjects(o, KARaceIngUtil.OVERLAP).isEmpty()) {
                add(violated, details, OVERLAP_COUNTERPART, file(o) + ": " + KARaceIngUtil.nameOf(o) + " : " + o.eClass().getName());
                overlap++;
            }
        }

        // (ii) and the invariants of (iv), generated from the constraints now
        UVLModel model = (UVLModel) uvl;
        List<Path> store = test.constraintStore.files();
        StringBuilder generated = new StringBuilder();
        int problemSpace = problemSpace(model, read(store.get(1)), generated, violated, details);

        // (iv): feature_tree.ocl of the store and the invariants generated now
        Path now;
        try {
            now = Files.createTempFile("feature_constraints_now", ".ocl");
            Files.writeString(now, generated.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<Path> truth = generated.isEmpty() ? List.of(store.get(0)) : List.of(store.get(0), now);
        FeatureModelConstraints.Report current = FeatureModelConstraints.check(test.vsum, truth);
        for (FeatureModelConstraints.Violation v : current.violations()) {
            add(violated, details, "(iv) " + v.constraint(), v.message());
        }

        // VOCL as the V-SUM reports it from its constraint store
        FeatureModelConstraints.Report report = test.checkConfigurations();
        for (FeatureModelConstraints.Violation v : report.violations()) {
            add(violated, details, "VOCL " + v.constraint(), v.message());
        }

        Map<String, Integer> columns = new LinkedHashMap<>();
        columns.put("(i)", overlap);
        columns.put("(ii)", problemSpace);
        columns.put("(iii.a)", violated.getOrDefault(R1, 0) + violated.getOrDefault(R2, 0));
        columns.put("(iii.b)", violated.getOrDefault(ARTEFACT_WITHOUT_FEATURE, 0));
        columns.put("(iv)", current.violations().size());
        columns.put("VOCL violated", report.violations().size());
        columns.put("VOCL not evaluated", report.notEvaluated().size());
        return new Measurement(violated, report.notEvaluated(), details, columns);
    }

    // ------------------------------------------------------------------ (i), the overlap obligations

    /** The obligations of the overlap rules that create 1:1 counterparts (K4, K11, K10, K8) without counterpart. */
    private static int obligations(KARaceIngTestBase test, Map<String, Integer> violated, Map<String, List<String>> details) {
        int n = 0;
        for (String file : List.of("des.cad", "crash.cad", "kin.cad", "aero.cad")) {
            for (EObject assembly : all(test, file)) {
                if (!is(assembly, "Assembly")) {
                    continue;
                }
                List<EObject> children = list(assembly, "children");
                boolean ordered = !overlapIn(test, assembly, "karaceing.bom").isEmpty();
                for (EObject part : children) {
                    // K4 (OverlapCadToBom.createItemForNewPart): a part gets an item if its assembly or another part is ordered
                    if (part instanceof DocumentObject d && OverlapUtil.isPart(d) && overlapIn(test, part, "karaceing.bom").isEmpty()
                            && (ordered || children.stream().anyMatch(s -> s != part && !overlapIn(test, s, "karaceing.bom").isEmpty()))) {
                        add(violated, details, "(i) K4 CAD->BOM", file + ": " + KARaceIngUtil.nameOf(part));
                        n++;
                    }
                }
                // K10 (OverlapCadToSimulink.createParameterSets): a subsystem that mirrors a part mirrors every part
                for (EObject subSystem : overlapIn(test, assembly, "sim.simulink")) {
                    if (!is(subSystem, "SubSystem")) {
                        continue;
                    }
                    n += mirrored(test, children, subSystem, "(i) K10 CAD->SIM", file, violated, details, null);
                }
            }
        }
        for (EObject container : all(test, "elec.electrical")) {
            if (!is(container, "Circuit") && !is(container, "ElectricalDesign")) {
                continue;
            }
            List<EObject> elements = list(container, "elements");
            if (is(container, "Circuit")) {
                // K11 (OverlapElectricalToBom.createItemForNewDevice): a device of an ordered circuit, or of a circuit with
                // another ordered element, gets an item
                boolean ordered = !overlapIn(test, container, "karaceing.bom").isEmpty();
                for (EObject device : elements) {
                    if (is(device, "Device") && overlapIn(test, device, "karaceing.bom").isEmpty()
                            && (ordered || elements.stream().anyMatch(s -> s != device && !overlapIn(test, s, "karaceing.bom").isEmpty()))) {
                        add(violated, details, "(i) K11 ELEC->BOM", "elec.electrical: " + KARaceIngUtil.nameOf(device));
                        n++;
                    }
                }
            }
            // K8 (OverlapElectricalToSimulink.elementAdded): a subsystem that mirrors a device mirrors every device
            for (EObject subSystem : overlapIn(test, container, "sim.simulink")) {
                if (KARaceIngUtil.isAlive(subSystem) && is(subSystem, "SubSystem")) {
                    n += mirrored(test, elements, subSystem, "(i) K8 ELEC->SIM", "elec.electrical", violated, details, "Device");
                }
            }
        }
        return n;
    }

    /** Elements (of the given class, or all) without a block in the subsystem while a sibling has one there. */
    private static int mirrored(KARaceIngTestBase test, List<EObject> siblings, EObject subSystem, String condition, String file,
            Map<String, Integer> violated, Map<String, List<String>> details, String type) {
        List<EObject> blocks = list(subSystem, "subBlocks");
        int n = 0;
        for (EObject element : siblings) {
            if (type != null && !is(element, type) || blocksIn(test, element, blocks)) {
                continue;
            }
            if (siblings.stream().anyMatch(s -> s != element && blocksIn(test, s, blocks))) {
                add(violated, details, condition, file + ": " + KARaceIngUtil.nameOf(element));
                n++;
            }
        }
        return n;
    }

    private static boolean blocksIn(KARaceIngTestBase test, EObject element, List<EObject> blocks) {
        return test.correspondences().getCorrespondingEObjects(element, KARaceIngUtil.OVERLAP).stream().anyMatch(blocks::contains);
    }

    /** The living overlap partners of the element in the given model file. */
    private static List<EObject> overlapIn(KARaceIngTestBase test, EObject element, String targetFile) {
        return test.correspondences().getCorrespondingEObjects(element, KARaceIngUtil.OVERLAP).stream()
                .filter(o -> KARaceIngUtil.isAlive(o) && targetFile.equals(file(o))).toList();
    }

    private static boolean is(EObject o, String className) {
        return o.eClass().getName().equals(className) || o.eClass().getEAllSuperTypes().stream().anyMatch(c -> c.getName().equals(className));
    }

    @SuppressWarnings("unchecked")
    private static List<EObject> list(EObject o, String reference) {
        var feature = o.eClass().getEStructuralFeature(reference);
        return feature == null ? List.of() : List.copyOf((List<EObject>) o.eGet(feature));
    }

    private static List<EObject> all(KARaceIngTestBase test, String file) {
        EObject root = test.inVsum(file, null);
        List<EObject> result = new ArrayList<>();
        if (root != null) {
            result.add(root);
            root.eAllContents().forEachRemaining(result::add);
        }
        return result;
    }

    // ------------------------------------------------------------------ (ii), the constraint store

    /**
     * Counts the cross-tree constraints whose stored invariant is missing or names other features than the invariant
     * generated now, the constraints that cannot be translated or name a feature that left the tree, and the stored
     * invariants without constraint; appends the generated invariants to {@code generated}. The same definition as in
     * the x-PPU ablation.
     */
    static int problemSpace(UVLModel model, String stored, StringBuilder generated, Map<String, Integer> violated,
            Map<String, List<String>> details) {
        Map<String, Set<String>> storedFeatures = new LinkedHashMap<>();
        Matcher m = STORED.matcher(stored);
        while (m.find()) {
            storedFeatures.put(m.group(1), features(m.group(2)));
        }
        Set<String> names = new HashSet<>();
        List<Constraint> constraints = model.getConstraints() == null ? List.of() : model.getConstraints().getConstraint();
        StringBuilder blocks = new StringBuilder();
        for (Constraint c : constraints) {
            String name = c.getName();
            names.add(name);
            UVLConstraintsToVitruvOCL.Invariant inv;
            try {
                inv = UVLConstraintsToVitruvOCL.translateConstraint(c, name);
            } catch (RuntimeException e) {
                add(violated, details, PROBLEM_SPACE, name + ": not translatable");
                continue;
            }
            if (inv.warnings().stream().anyMatch(w -> w.contains("no longer part of the feature tree"))) {
                add(violated, details, PROBLEM_SPACE, name + ": names a removed feature");
                continue;
            }
            blocks.append(inv.render(UVLConstraintsToVitruvOCL.Options.defaults())).append('\n');
            if (!features(inv.ocl()).equals(storedFeatures.get(name))) {
                add(violated, details, PROBLEM_SPACE, name + (storedFeatures.containsKey(name) ? ": stale invariant" : ": no invariant"));
            }
        }
        storedFeatures.keySet().stream().filter(n -> !names.contains(n))
                .forEach(n -> add(violated, details, PROBLEM_SPACE, n + ": invariant without constraint"));
        if (!blocks.isEmpty()) {
            UVLConstraintsToVitruvOCL.Options.defaults().header().forEach(l -> generated.append(l).append('\n'));
            generated.append('\n').append(blocks);
        }
        return violated.getOrDefault(PROBLEM_SPACE, 0);
    }

    private static Set<String> features(String ocl) {
        Set<String> out = new LinkedHashSet<>();
        Matcher m = FEATURE_REF.matcher(ocl);
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    private static String read(Path p) {
        try {
            return Files.exists(p) ? Files.readString(p, StandardCharsets.UTF_8) : "";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The features that violate R1 and R2 (for the comparison with the VitruvOCL rules). */
    static Map<String, List<String>> realisation(KARaceIngTestBase test) {
        Measurement m = measure(test, Set.of());
        Map<String, List<String>> out = new LinkedHashMap<>();
        out.put(R1, m.details().getOrDefault(R1, List.of()));
        out.put(R2, m.details().getOrDefault(R2, List.of()));
        return out;
    }

    private static void add(Map<String, Integer> violated, Map<String, List<String>> details, String condition, String detail) {
        violated.merge(condition, 1, Integer::sum);
        details.computeIfAbsent(condition, k -> new ArrayList<>()).add(detail);
    }

    /** An element of a domain model (not the feature model, a configuration or a requirement) that still exists. */
    private static boolean isArtefact(EObject o) {
        return KARaceIngUtil.isAlive(o) && !NO_DOMAIN_MODEL.contains(file(o)) && !"Requirement".equals(o.eClass().getName());
    }

    private static boolean isRootOrDomainRoot(Feature f) {
        Feature parent = KARaceIngUtil.parentFeature(f);
        return FeatureTreeUtil.isRootFeature(f) || (parent != null && FeatureTreeUtil.isRootFeature(parent));
    }

    private static String file(EObject o) {
        return o.eResource() == null ? "?" : o.eResource().getURI().lastSegment();
    }

    private static List<EObject> domainElements(KARaceIngTestBase test) {
        List<EObject> all = new ArrayList<>();
        for (String file : InitialStateLoader.MODEL_FILES) {
            if (NO_DOMAIN_MODEL.contains(file)) {
                continue;
            }
            EObject root = test.inVsum(file, null);
            if (root != null) {
                all.add(root);
                root.eAllContents().forEachRemaining(all::add);
            }
        }
        return all;
    }
}
