package tools.vitruv.methodologisttemplate.vsum.karaceing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.eclipse.emf.ecore.EObject;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import tools.vitruv.methodologisttemplate.vsum.karaceing.KARaceIngChangePropagationSpecifications.RuleKind;

/**
 * Ablation of the consistency preservation rules: every KA-RaceIng scenario (Scenario1Test - Scenario6Test,
 * ReportScenarioTest) is run once with all rules and once with each rule kind switched off (FCPR, CPR, ConfCPR, constraint
 * rules; {@link RuleKind}). After each run the violated consistency conditions and the VitruvOCL errors are counted
 * ({@link ConsistencyConditions}) and compared with the run with all rules. A rule kind is needed if switching it off
 * leaves conditions violated that the full rule set keeps (or makes the scenario's expected outcome fail): the rules do
 * more than produce activity.
 *
 * <p>Each scenario method runs unchanged. Without a rule kind its own expectations may fail or the propagation may throw;
 * the run then stops there. The first failed expectation and the number of changes that were committed up to that point
 * (compared with the full run) are recorded, and the state reached is measured.
 *
 * <p>2026-12-14 (evening): the conditions are measured as in the x-PPU ablation ({@link ConsistencyConditions#COLUMNS});
 * ablation.json has them per run ({@code columns}).
 *
 * <p>Opt-in, as it opens about 330 VSUMs: {@code mvn test -pl vsum -Dtest=AblationTest -Dkaraceing.ablation=true}. A
 * subset: {@code -Dkaraceing.ablation.scenarios=<regex>} on {@code Class.method}, e.g. {@code Scenario4Test.*}. The
 * results are written to {@code target/ablation/ablation.md} and {@code ablation.json}.
 */
@EnabledIfSystemProperty(named = AblationTest.PROPERTY, matches = "true")
public class AblationTest {

    static final String PROPERTY = "karaceing.ablation";
    static final String SCENARIO_FILTER = "karaceing.ablation.scenarios";
    static final Path OUTPUT = Path.of("target", "ablation");

    private static final List<Class<? extends KARaceIngTestBase>> SCENARIO_CLASSES = List.of(Scenario1Test.class, Scenario2Test.class,
            Scenario3Test.class, Scenario4Test.class, Scenario5Test.class, Scenario6Test.class, ReportScenarioTest.class);

    /** The rule sets: all rules (null) and each kind switched off. */
    private static final List<RuleKind> RULE_SETS = Stream.concat(Stream.of((RuleKind) null), Arrays.stream(RuleKind.values())).toList();

    /** The result of one scenario run with one rule set. */
    record Run(String scenario, String displayName, RuleKind switchedOff, int committedChanges, String outcome,
            ConsistencyConditions.Measurement measurement, long millis) {

        boolean completed() {
            return outcome.equals("completed");
        }

        String ruleSet() {
            return label(switchedOff);
        }
    }

    /** Comparison of a run without a rule kind with the run of the same scenario with all rules. */
    record Delta(Run full, Run ablated) {

        /** Conditions violated without the rule kind but not with all rules, or violated more often. */
        Map<String, Integer> newViolations() {
            Map<String, Integer> out = new LinkedHashMap<>();
            ablated.measurement().violated().forEach((condition, n) -> {
                int before = full.measurement().violated().getOrDefault(condition, 0);
                if (n > before) {
                    out.put(condition, n - before);
                }
            });
            return out;
        }

        /** Conditions violated with all rules but no longer without the rule kind (e.g. the step that violates it did not run). */
        Set<String> fewerViolations() {
            return full.measurement().violated().keySet().stream()
                    .filter(c -> ablated.measurement().violated().getOrDefault(c, 0) < full.measurement().violated().get(c))
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        }

        int newVoclErrors() {
            return Math.max(0, ablated.measurement().voclErrors().size() - full.measurement().voclErrors().size());
        }

        boolean differs() {
            return !ablated.completed() || !newViolations().isEmpty() || newVoclErrors() > 0;
        }
    }

    private static final List<Run> RUNS = new ArrayList<>();

    static String label(RuleKind kind) {
        return kind == null ? "all rules" : "without " + switch (kind) {
            case FCPR -> "FCPR";
            case CPR -> "CPR";
            case CONF_CPR -> "ConfCPR";
            case CONSTRAINT -> "constraint rules";
        };
    }

    // ------------------------------------------------------------------ tests

    @Test
    @DisplayName("Every specification of the VSUM has a rule kind; every kind has specifications")
    void everySpecificationHasAKind() {
        Map<RuleKind, Long> perKind = KARaceIngChangePropagationSpecifications.all().stream()
                .collect(Collectors.groupingBy(KARaceIngChangePropagationSpecifications::kindOf, Collectors.counting()));
        assertEquals(Set.of(RuleKind.values()), perKind.keySet(), perKind.toString());
        for (RuleKind kind : RuleKind.values()) {
            assertEquals(KARaceIngChangePropagationSpecifications.all().size() - perKind.get(kind),
                    KARaceIngChangePropagationSpecifications.allExcept(kind).size(), kind.toString());
        }
    }

    /**
     * The ablation measures (iii.a) in Java ({@link ConsistencyConditions}); on the initial state it must report the same
     * features as the VitruvOCL rules of {@code feature_realisation.ocl} (R1: none, R2: the 24 abstract grouping features).
     */
    @Test
    @DisplayName("(iii.a) in Java agrees with feature_realisation.ocl on the initial state")
    void realisationAgreesWithVitruvOCL(@TempDir Path folder) {
        KARaceIngTestBase test = new Scenario1Test();
        test.openInitialState(folder);
        try {
            Map<String, List<String>> java = ConsistencyConditions.realisation(test);
            FeatureModelConstraints.Report vocl = FeatureModelConstraints.checkRealisation(test.vsum);
            assertTrue(vocl.notEvaluated().isEmpty(), vocl.notEvaluated().toString());
            assertEquals(Set.copyOf(featureNames(vocl.messages("R1_ConcreteFeatureRealised"))), Set.copyOf(java.get(ConsistencyConditions.R1)), "R1");
            assertEquals(Set.copyOf(featureNames(vocl.messages("R2_AbstractFeatureNotRealised"))), Set.copyOf(java.get(ConsistencyConditions.R2)), "R2");
        } finally {
            test.vsum.dispose();
        }
    }

    private static List<String> featureNames(List<String> messages) {
        return messages.stream().map(m -> m.replaceFirst("^Feature \"?([^\"\\s]+)\"? .*$", "$1")).toList();
    }

    /**
     * One dynamic test per scenario and rule set (the run with all rules first), then the evaluation: with all rules every
     * scenario completes, and switching off any rule kind changes the outcome of at least one scenario.
     */
    @TestFactory
    @DisplayName("Ablation: the KA-RaceIng scenarios with each rule kind switched off")
    Stream<DynamicTest> ablation() {
        String filter = System.getProperty(SCENARIO_FILTER, ".*");
        List<DynamicTest> tests = new ArrayList<>();
        for (Class<? extends KARaceIngTestBase> type : SCENARIO_CLASSES) {
            for (Method method : scenarioMethods(type)) {
                String scenario = type.getSimpleName() + "." + method.getName();
                if (!scenario.matches(filter)) {
                    continue;
                }
                for (RuleKind kind : RULE_SETS) {
                    tests.add(DynamicTest.dynamicTest(scenario + " (" + label(kind) + ")", () -> RUNS.add(run(type, method, kind))));
                }
            }
        }
        tests.add(DynamicTest.dynamicTest("evaluation", AblationTest::evaluate));
        return tests.stream();
    }

    private static List<Method> scenarioMethods(Class<?> type) {
        return Arrays.stream(type.getDeclaredMethods())
                .filter(m -> m.isAnnotationPresent(Test.class) && !m.isAnnotationPresent(Disabled.class))
                .sorted(Comparator.comparing(Method::getName)).toList();
    }

    private static Run run(Class<? extends KARaceIngTestBase> type, Method method, RuleKind switchedOff) throws Exception {
        long start = System.currentTimeMillis();
        Path folder = Files.createTempDirectory("karaceing-ablation");
        KARaceIngTestBase test = type.getDeclaredConstructor().newInstance();
        test.switchedOff = switchedOff;
        test.openInitialState(folder);
        String outcome = "completed";
        ConsistencyConditions.Measurement measurement;
        try {
            Set<EObject> overlapped = ConsistencyConditions.overlapped(test);
            try {
                method.setAccessible(true);
                method.invoke(test);
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                outcome = (cause instanceof AssertionError ? "expectation failed: " : "error: " + cause.getClass().getSimpleName() + ": ")
                        + firstLine(cause.getMessage());
            }
            measurement = ConsistencyConditions.measure(test, overlapped);
        } finally {
            test.vsum.dispose();
            delete(folder);
        }
        DisplayName name = method.getAnnotation(DisplayName.class);
        Run run = new Run(type.getSimpleName() + "." + method.getName(), name == null ? method.getName() : name.value(), switchedOff,
                test.committedChanges, outcome, measurement, System.currentTimeMillis() - start);
        System.out.println("[Ablation] " + run.scenario() + " (" + run.ruleSet() + "): " + run.outcome() + "; " + run.committedChanges()
                + " changes; violated " + measurement.violated() + "; VitruvOCL errors " + measurement.voclErrors().size());
        return run;
    }

    // ------------------------------------------------------------------ evaluation

    private static void evaluate() throws IOException {
        Map<String, Run> full = new LinkedHashMap<>();
        List<Delta> deltas = new ArrayList<>();
        for (Run run : RUNS) {
            if (run.switchedOff() == null) {
                full.put(run.scenario(), run);
            } else if (full.containsKey(run.scenario())) {   // the full run of a scenario comes first; missing if it threw
                deltas.add(new Delta(full.get(run.scenario()), run));
            }
        }
        Files.createDirectories(OUTPUT);
        Files.writeString(OUTPUT.resolve("ablation.md"), markdown(full, deltas));
        Files.writeString(OUTPUT.resolve("ablation.json"), json(full, deltas));
        System.out.println("[Ablation] results: " + OUTPUT.toAbsolutePath().resolve("ablation.md"));

        List<String> incomplete = full.values().stream().filter(r -> !r.completed()).map(r -> r.scenario() + ": " + r.outcome()).toList();
        assertTrue(incomplete.isEmpty(), "with all rules every scenario completes: " + incomplete);
        for (RuleKind kind : RuleKind.values()) {
            assertTrue(deltas.stream().anyMatch(d -> d.ablated().switchedOff() == kind && d.differs()),
                    label(kind) + ": no scenario changes its outcome, the rule kind is not shown to be needed");
        }
    }

    private static String markdown(Map<String, Run> full, List<Delta> deltas) {
        StringBuilder sb = new StringBuilder("# Ablation of the KA-RaceIng consistency rules\n\n");
        sb.append(full.size()).append(" scenarios, each run with all rules and with one rule kind switched off. ")
                .append("*New violated conditions*: conditions violated without the rule kind but not (as often) with all rules. ")
                .append("*VOCL errors*: VitruvOCL rules that do not evaluate. *Expectation failed*: the scenario's own assertions fail; ")
                .append("the run stops there, *changes* gives the committed changes against the full run.\n\n");
        sb.append("## Summary\n\n| Rule set | Expectation failed | Error | Scenarios with new violated conditions | New violated conditions | New violations | New VOCL errors |\n")
                .append("|---|---|---|---|---|---|---|\n");
        for (RuleKind kind : RuleKind.values()) {
            List<Delta> ds = deltas.stream().filter(d -> d.ablated().switchedOff() == kind).toList();
            sb.append("| ").append(label(kind))
                    .append(" | ").append(ds.stream().filter(d -> d.ablated().outcome().startsWith("expectation failed")).count())
                    .append(" | ").append(ds.stream().filter(d -> d.ablated().outcome().startsWith("error")).count())
                    .append(" | ").append(ds.stream().filter(d -> !d.newViolations().isEmpty()).count())
                    .append(" | ").append(ds.stream().mapToInt(d -> d.newViolations().size()).sum())
                    .append(" | ").append(ds.stream().mapToInt(d -> d.newViolations().values().stream().mapToInt(Integer::intValue).sum()).sum())
                    .append(" | ").append(ds.stream().mapToInt(Delta::newVoclErrors).sum()).append(" |\n");
        }
        sb.append("\n## Conditions (the columns of the x-PPU ablation), summed over the scenarios\n\n| Rules | ")
                .append(String.join(" | ", ConsistencyConditions.COLUMNS)).append(" |\n|---|").append("---:|".repeat(ConsistencyConditions.COLUMNS.size())).append('\n');
        List<RuleKind> sets = new ArrayList<>();
        sets.add(null);
        sets.addAll(Arrays.asList(RuleKind.values()));
        for (RuleKind kind : sets) {
            List<Run> rs = kind == null ? List.copyOf(full.values()) : deltas.stream().map(Delta::ablated).filter(r -> r.switchedOff() == kind).toList();
            sb.append("| ").append(label(kind));
            for (String c : ConsistencyConditions.COLUMNS) {
                sb.append(" | ").append(rs.stream().mapToInt(r -> r.measurement().columns().getOrDefault(c, 0)).sum());
            }
            sb.append(" |\n");
        }
        sb.append("\nWith all rules: ").append(full.values().stream().filter(Run::completed).count()).append(" of ").append(full.size())
                .append(" scenarios complete.\n\n## Per scenario\n\n| Scenario | Rule set | Outcome | Changes | New violated conditions | No longer violated | New VOCL errors |\n")
                .append("|---|---|---|---|---|---|---|\n");
        for (Delta d : deltas) {
            sb.append("| ").append(d.ablated().scenario()).append(" | ").append(d.ablated().ruleSet()).append(" | ").append(md(d.ablated().outcome()))
                    .append(" | ").append(d.ablated().committedChanges()).append("/").append(d.full().committedChanges())
                    .append(" | ").append(md(d.newViolations().entrySet().stream().map(e -> e.getKey() + " (+" + e.getValue() + ")").collect(Collectors.joining(", "))))
                    .append(" | ").append(md(String.join(", ", d.fewerViolations())))
                    .append(" | ").append(d.newVoclErrors()).append(" |\n");
        }
        return sb.toString();
    }

    private static String json(Map<String, Run> full, List<Delta> deltas) {
        List<Run> all = new ArrayList<>(full.values());
        deltas.forEach(d -> all.add(d.ablated()));
        return "[" + all.stream().map(r -> "{\"scenario\":" + ConstraintStore.json(r.scenario()) + ",\"displayName\":" + ConstraintStore.json(r.displayName())
                + ",\"ruleSet\":" + ConstraintStore.json(r.ruleSet()) + ",\"outcome\":" + ConstraintStore.json(r.outcome())
                + ",\"committedChanges\":" + r.committedChanges() + ",\"millis\":" + r.millis()
                + ",\"violated\":{" + r.measurement().violated().entrySet().stream().map(e -> ConstraintStore.json(e.getKey()) + ":" + e.getValue())
                        .collect(Collectors.joining(","))
                + "},\"columns\":{" + r.measurement().columns().entrySet().stream().map(e -> ConstraintStore.json(e.getKey()) + ":" + e.getValue())
                        .collect(Collectors.joining(","))
                + "},\"details\":{" + r.measurement().details().entrySet().stream().map(e -> ConstraintStore.json(e.getKey()) + ":["
                        + e.getValue().stream().limit(20).map(ConstraintStore::json).collect(Collectors.joining(",")) + "]").collect(Collectors.joining(","))
                + "},\"voclErrors\":[" + r.measurement().voclErrors().stream().map(e -> ConstraintStore.json(firstLine(e))).collect(Collectors.joining(","))
                + "]}").collect(Collectors.joining(",\n")) + "]\n";
    }

    private static String md(String s) {
        return s.replace("|", "\\|").replace("\n", " ");
    }

    private static String firstLine(String s) {
        if (s == null) {
            return "";
        }
        String line = s.lines().findFirst().orElse("");
        return line.length() > 200 ? line.substring(0, 200) + "..." : line;
    }

    private static void delete(Path folder) {
        try (Stream<Path> paths = Files.walk(folder)) {
            paths.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
