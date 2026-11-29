import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.regelsuche.math.algorithms.equivalence.Monomial;
import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.linalg.AffineObservationEvaluation;
import de.regelsuche.math.algorithms.linalg.AffineObservationReduction;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.ExactMatrix;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.ExactVector;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Certificate;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Infeasible;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Optimal;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Problem;
import de.regelsuche.math.algorithms.linalg.RecurrenceInvariantSynthesis;
import de.regelsuche.math.algorithms.linalg.RecurrenceObservationKrylov;
import de.regelsuche.representation.RepresentationBridge.Budget;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.linalg.LinearProgramSdk;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A research consumer: all discovery and LP solving uses the existing Regelsuche Java implementation. */
public final class BiologyStudy {
    private static final int WORK = 5_000_000;
    private static final OptimizationBudget LP_BUDGET = new OptimizationBudget(20_000_000, 100_000, 32, 60_000);

    private BiologyStudy() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 3) throw new IllegalArgumentException("models.json results.json source-commit");
        long start = System.nanoTime();
        byte[] fixtureBytes = Files.readAllBytes(Path.of(args[0]));
        var mapper = new ObjectMapper();
        JsonNode fixture = mapper.readTree(fixtureBytes);
        long inputNs = System.nanoTime() - start;
        var report = obj("schema", "regelsuche-biology-results-v1", "source_commit", args[2],
            "fixture_sha256", sha256(fixtureBytes), "java", System.getProperty("java.runtime.version"),
            "jackson_databind", mapper.version().toString(), "input_parse_ns", inputNs,
            "mimulus", mimulus(fixture.get("mimulus")), "metabolism", metabolism(fixture.get("metabolism")));
        report.put("consumer_total_before_serialization_ns", System.nanoTime() - start);
        mapper.writerWithDefaultPrettyPrinter().writeValue(Path.of(args[1]).toFile(), report);
        System.out.println("Wrote real Regelsuche results to " + args[1]);
    }

    private static Map<String, Object> mimulus(JsonNode fixture) throws Exception {
        long formationStart = System.nanoTime();
        JsonNode p = fixture.get("parameters");
        Rational d = rat(p.get("D")), a = rat(p.get("A")), g = rat(p.get("G"));
        Rational f = rat(p.get("F")), o = rat(p.get("O")), s = rat(p.get("S")), r = rat(p.get("R"));
        Rational oneMinusG = Rational.ONE.subtract(g), foa = f.multiply(o).multiply(a), sr = s.multiply(r);
        var matrix = List.of(List.of(d.multiply(oneMinusG), foa.multiply(oneMinusG), foa.multiply(oneMinusG)),
            List.of(d.multiply(g), foa.multiply(g), foa.multiply(g)), List.of(Rational.ZERO, sr, sr));
        var weights = vector(fixture.get("observation"));
        var zero = new ExactVector(Collections.nCopies(3, Rational.ZERO));
        var exactMatrix = new ExactMatrix(matrix);
        var transition = new RecurrenceInvariantSynthesis.Transition(exactMatrix, zero);
        var observation = Polynomial.zero();
        for (int i = 0; i < weights.size(); i++) {
            observation = observation.add(Polynomial.term(Monomial.variable("x" + i), weights.get(i)));
        }
        var directTransition = new AffineObservationReduction.Transition(exactMatrix, zero);
        var directObservation = new AffineObservationReduction.Observation(new ExactVector(weights), Rational.ZERO);
        long formationNs = System.nanoTime() - formationStart;
        var source = obj("matrix", matrix.stream().map(BiologyStudy::texts).toList(), "observation", texts(weights));
        var workloads = new ArrayList<Map<String, Object>>();
        List<Rational> coefficients = null;
        for (JsonNode workload : fixture.get("workloads")) {
            var indices = new ArrayList<BigInteger>();
            for (JsonNode index : workload.get("indices")) indices.add(index.bigIntegerValue());
            long preparationStart = System.nanoTime();
            var prepared = RecurrenceObservationKrylov.prepare(transition, observation, new Budget(WORK));
            var plan = complete(prepared);
            long prepareNs = System.nanoTime() - preparationStart;
            coefficients = plan.coefficients();
            int prepareWork = prepared.work().consumedWorkUnits();
            long indicesStart = System.nanoTime();
            var indexed = plan.prepareQueries(indices, new Budget(prepared.work().remainingWorkUnits()));
            var queryPlan = complete(indexed);
            long indexNs = System.nanoTime() - indicesStart;
            int indexWork = indexed.work().consumedWorkUnits();

            long directStart = System.nanoTime();
            var direct = AffineObservationEvaluation.prepareIndexed(directTransition, directObservation,
                indices, fixture.get("initial_states").size(), new Budget(WORK));
            var directPlan = completeDirect(direct);
            long directPrepareNs = System.nanoTime() - directStart;
            int directPrepareWork = direct.work().consumedWorkUnits();
            int recurrenceRemaining = indexed.work().remainingWorkUnits();
            int directRemaining = direct.work().remainingWorkUnits();
            int recurrenceTotal = prepareWork + indexWork, directTotal = directPrepareWork;
            long recurrenceQueryNs = 0, directQueryNs = 0;
            var starts = new ArrayList<Map<String, Object>>();
            for (JsonNode initial : fixture.get("initial_states")) {
                var state = vector(initial);
                long queryStart = System.nanoTime();
                var result = queryPlan.valuesFor(state, new Budget(recurrenceRemaining));
                var values = complete(result);
                recurrenceQueryNs += System.nanoTime() - queryStart;
                recurrenceRemaining = result.work().remainingWorkUnits();
                recurrenceTotal += result.work().consumedWorkUnits();
                long directQueryStart = System.nanoTime();
                var directResult = directPlan.valuesFor(new ExactVector(state), new Budget(directRemaining));
                var directValues = completeDirect(directResult);
                directQueryNs += System.nanoTime() - directQueryStart;
                directRemaining = directResult.work().remainingWorkUnits();
                directTotal += directResult.work().consumedWorkUnits();
                if (!values.equals(directValues)) throw new AssertionError("direct projection and Krylov differ");
                int maximumBits = values.stream().mapToInt(value -> Math.max(value.numerator().abs().bitLength(),
                    value.denominator().bitLength())).max().orElse(0);
                starts.add(obj("initial", texts(state), "values_sha256", digestValues(values),
                    "direct_equal", true, "maximum_value_bits", maximumBits,
                    "recurrence_work", result.work().consumedWorkUnits(),
                    "direct_work", directResult.work().consumedWorkUnits()));
            }
            workloads.add(obj("id", workload.get("id").asText(), "indices", indices, "order", plan.order(),
                "starts", starts,
                "recurrence_cost", obj("prepare_and_proof", prepareWork, "prepare_indices_and_proof", indexWork,
                    "total", recurrenceTotal, "prepare_ns", prepareNs, "prepare_indices_ns", indexNs,
                    "queries_ns", recurrenceQueryNs, "total_ns", prepareNs + indexNs + recurrenceQueryNs),
                "direct_cost", obj("prepare_indices", directPrepareWork, "selected_strategy", directPlan.strategy().name(),
                    "total", directTotal, "prepare_ns", directPrepareNs, "queries_ns", directQueryNs,
                    "total_ns", directPrepareNs + directQueryNs)));
        }
        var stopped = RecurrenceObservationKrylov.prepare(transition, observation, new Budget(0));
        var first = rowTimes(weights, matrix);
        var second = rowTimes(first, matrix);
        return obj("id", fixture.get("id").asText(), "api", "public math core: RecurrenceObservationKrylov",
            "source", source, "model_formation_ns", formationNs,
            "certificate", obj("source", source, "kind", "UNIVERSAL_MINIMAL_RECURRENCE", "order", coefficients.size(),
                "coefficients", texts(coefficients), "wM", texts(first), "wM2", texts(second),
                "minimality_minor_columns", List.of(0, 1), "minimality_minor",
                weights.get(0).multiply(first.get(1)).subtract(weights.get(1).multiply(first.get(0))).toString()),
            "budget_stop", obj("status", stopped.status().name(), "has_value", stopped.value().isPresent()),
            "workloads", workloads);
    }

    private static List<Map<String, Object>> metabolism(JsonNode fixture) {
        var rows = new ArrayList<Map<String, Object>>();
        for (JsonNode scenario : fixture.get("scenarios")) {
            rows.add(metabolismScenario(fixture, scenario));
        }
        return rows;
    }

    private static Map<String, Object> metabolismScenario(JsonNode fixture, JsonNode scenario) {
        long formationStart = System.nanoTime();
        var model = metabolicProblem(fixture.get("networks"), scenario);
        var problem = model.problem();
        long formationNs = System.nanoTime() - formationStart;
        long searchStart = System.nanoTime();
        var result = LinearProgramSdk.search(problem, LP_BUDGET, CancellationToken.NONE);
        long searchNs = System.nanoTime() - searchStart;
        var row = obj("id", scenario.get("id").asText(), "api", "LinearProgramSdk.search", "source", source(problem),
            "reaction_order", model.reactions().stream().map(reaction -> reaction.get("id").asText()).toList(),
            "constraint_order", model.constraintOrder(), "status", result.status().name(), "reason", result.reason(),
            "model_formation_ns", formationNs, "search_and_internal_verification_work", result.work(),
            "search_and_internal_verification_ns", searchNs);
        if (result.certificate().isPresent()) {
            appendCertificateVerification(row, problem, result.certificate().orElseThrow(), result.work(),
                formationNs + searchNs);
        }
        var stopped = LinearProgramSdk.search(problem, new OptimizationBudget(1, 100_000, 32, 60_000), CancellationToken.NONE);
        row.put("budget_stop", obj("status", stopped.status().name(), "reason", stopped.reason(),
            "work", stopped.work(), "has_certificate", stopped.certificate().isPresent()));
        return row;
    }

    private record MetabolicProblem(Problem problem, List<JsonNode> reactions, List<String> constraintOrder) { }

    private static MetabolicProblem metabolicProblem(JsonNode networks, JsonNode scenario) {
        var network = copyNetwork(networks, scenario.get("network").asText());
        var reactions = new ArrayList<JsonNode>();
        network.get("reactions").forEach(reactions::add);
        applyReactionChanges(reactions, scenario.get("changes"));

        var matrix = new ArrayList<List<ExactRational>>();
        var limits = new ArrayList<ExactRational>();
        var labels = new ArrayList<String>();
        addBalanceConstraints(network.get("metabolites"), reactions, matrix, limits, labels);

        var objective = new ArrayList<ExactRational>();
        for (int i = 0; i < reactions.size(); i++) {
            var reaction = reactions.get(i);
            String id = reaction.get("id").asText();
            objective.add(id.equals(scenario.get("objective").asText()) ? ExactRational.ONE : ExactRational.ZERO);
            for (String key : List.of("lower", "upper")) {
                if (reaction.get(key).isNull()) continue;
                var bound = new ArrayList<>(Collections.nCopies(reactions.size(), ExactRational.ZERO));
                boolean lower = key.equals("lower");
                bound.set(i, lower ? ExactRational.NEGATIVE_ONE : ExactRational.ONE);
                matrix.add(List.copyOf(bound));
                var value = rational(reaction.get(key));
                limits.add(lower ? value.negate() : value);
                labels.add("bound:" + id + ":" + key);
            }
        }
        return new MetabolicProblem(new Problem(matrix, limits, objective), reactions, labels);
    }

    private static JsonNode copyNetwork(JsonNode networks, String networkId) {
        JsonNode network = null;
        for (JsonNode candidate : networks) {
            if (candidate.get("id").asText().equals(networkId)) network = candidate.deepCopy();
        }
        if (network == null) throw new IllegalArgumentException("unknown network");
        return network;
    }

    private static void applyReactionChanges(List<JsonNode> reactions, JsonNode changes) {
        for (JsonNode change : changes) {
            var reaction = (ObjectNode) reactions.stream()
                .filter(candidate -> candidate.get("id").asText().equals(change.get("reaction").asText()))
                .findFirst().orElseThrow();
            if (change.has("metabolite")) {
                var stoichiometry = (ObjectNode) reaction.get("stoichiometry");
                stoichiometry.set(change.get("metabolite").asText(), change.get("coefficient"));
            } else {
                reaction.set("lower", change.get("lower"));
            }
        }
    }

    private static void addBalanceConstraints(JsonNode metabolites, List<JsonNode> reactions,
            List<List<ExactRational>> matrix, List<ExactRational> limits, List<String> labels) {
        for (JsonNode metabolite : metabolites) {
            var balance = new ArrayList<ExactRational>();
            for (JsonNode reaction : reactions) {
                JsonNode value = reaction.get("stoichiometry").get(metabolite.asText());
                balance.add(value == null ? ExactRational.ZERO : rational(value));
            }
            matrix.add(List.copyOf(balance));
            matrix.add(balance.stream().map(ExactRational::negate).toList());
            limits.add(ExactRational.ZERO);
            limits.add(ExactRational.ZERO);
            labels.add("balance:" + metabolite.asText() + ":+");
            labels.add("balance:" + metabolite.asText() + ":-");
        }
    }

    private static void appendCertificateVerification(Map<String, Object> row, Problem problem, Certificate certificate,
            long searchWork, long formationAndSearchNs) {
        long verifyStart = System.nanoTime();
        var verification = LinearProgramSdk.verify(problem, certificate, LP_BUDGET, CancellationToken.NONE);
        long verifyNs = System.nanoTime() - verifyStart;
        if (!verification.valid()) {
            throw new IllegalStateException("LP reverification failed: " + verification.status() + ": " + verification.reason());
        }
        row.put("certificate", certificate(certificate));
        row.put("reverification_status", verification.status().name());
        row.put("reverification_work", verification.work());
        row.put("reverification_ns", verifyNs);
        row.put("total_formation_search_reverification_ns", formationAndSearchNs + verifyNs);
        row.put("total_search_reverification_work", searchWork + verification.work());

        var damagedY = new ArrayList<>(certificate instanceof Optimal optimal ? optimal.y() : ((Infeasible) certificate).y());
        damagedY.set(0, ExactRational.NEGATIVE_ONE);
        Certificate damaged = certificate instanceof Optimal optimal
            ? new Optimal(problem, optimal.x(), damagedY) : new Infeasible(problem, damagedY);
        var corruptWitness = LinearProgramSdk.verify(problem, damaged, LP_BUDGET, CancellationToken.NONE);
        row.put("corrupt_witness_status", corruptWitness.status().name());
        var changedLimits = new ArrayList<>(problem.b());
        changedLimits.set(0, ExactRational.ONE);
        var changed = new Problem(problem.a(), changedLimits, problem.c());
        var changedSource = LinearProgramSdk.verify(changed, certificate, LP_BUDGET, CancellationToken.NONE);
        row.put("changed_source_status", changedSource.status().name());
    }

    private static Map<String, Object> certificate(Certificate certificate) {
        if (certificate instanceof Optimal optimal) {
            return obj("kind", "OPTIMAL", "source", source(optimal.source()),
                "x", exactTexts(optimal.x()), "y", exactTexts(optimal.y()));
        }
        if (certificate instanceof Infeasible infeasible) {
            return obj("kind", "INFEASIBLE", "source", source(infeasible.source()), "y", exactTexts(infeasible.y()));
        }
        throw new IllegalStateException("unexpected unbounded certificate for bounded objective");
    }

    private static Map<String, Object> source(Problem problem) {
        return obj("A", problem.a().stream().map(BiologyStudy::exactTexts).toList(),
            "b", exactTexts(problem.b()), "c", exactTexts(problem.c()));
    }

    private static List<Rational> rowTimes(List<Rational> row, List<List<Rational>> matrix) {
        var output = new ArrayList<Rational>();
        for (int j = 0; j < row.size(); j++) {
            Rational sum = Rational.ZERO;
            for (int i = 0; i < row.size(); i++) sum = sum.add(row.get(i).multiply(matrix.get(i).get(j)));
            output.add(sum);
        }
        return List.copyOf(output);
    }

    private static List<Rational> vector(JsonNode array) {
        var values = new ArrayList<Rational>();
        for (JsonNode value : array) values.add(rat(value));
        return List.copyOf(values);
    }

    private static Rational rat(JsonNode value) { return Rational.fromExact(rational(value)); }
    private static ExactRational rational(JsonNode value) { return ExactRational.parse(value.asText()); }
    private static List<String> texts(List<Rational> values) { return values.stream().map(Rational::toString).toList(); }
    private static List<String> exactTexts(List<ExactRational> values) { return values.stream().map(ExactRational::canonicalText).toList(); }

    private static <T> T complete(RecurrenceObservationKrylov.Result<T> result) {
        if (result.status() != RecurrenceObservationKrylov.Status.COMPLETE) throw new IllegalStateException("open recurrence: " + result.status());
        return result.value().orElseThrow();
    }

    private static <T> T completeDirect(AffineObservationReduction.Result<T> result) {
        if (result.status() != AffineObservationReduction.Status.COMPLETE) throw new IllegalStateException("open direct plan: " + result.status());
        return result.value().orElseThrow();
    }

    private static String digestValues(List<Rational> values) throws Exception {
        return sha256(String.join("\n", texts(values)).getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static Map<String, Object> obj(Object... entries) {
        var map = new LinkedHashMap<String, Object>();
        for (int i = 0; i < entries.length; i += 2) map.put((String) entries[i], entries[i + 1]);
        return map;
    }
}
