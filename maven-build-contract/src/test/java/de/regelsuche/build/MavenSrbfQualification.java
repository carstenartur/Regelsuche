package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.repositoryRoot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Opt-in upstream qualification; every cohort retains the ordinary 600-second Maven fork cap. */
@Timeout(value = 9, unit = TimeUnit.MINUTES)
class MavenSrbfQualification {
    static final ObjectMapper JSON = new ObjectMapper();
    static final List<String> COHORTS = List.of("core", "fixtures", "draws", "eval0", "eval1", "eval2");
    static final int COLLECTED_TESTS = 2324;
    static final String HISTORICAL_COMMIT = "103c0f90b08164c9dd73807b7d13ca43c46b542a";
    static final String EXPECTED_XFAIL = "tests.test_eval.test_draw_acceptance#test_an_attempts_journal_timing_leaves_out_the_catalogs_setup";
    static final Set<String> OPTIONAL_SKIPS = Set.of(
        "tests.test_eval.test_bingo_worker#test_the_worker_matches_the_installed_bingo",
        "tests.test_eval.test_dso_worker#test_numba_functions_are_cached_on_disk_and_not_compiled_here",
        "tests.test_eval.test_gpgomea_worker#test_the_configuration_names_only_arguments_the_real_regressor_takes",
        "tests.test_eval.test_operon_worker#test_the_configuration_names_only_arguments_the_real_regressor_takes",
        "tests.test_eval.test_qlattice_worker#test_the_calls_name_only_arguments_the_real_functions_take",
        "tests.test_eval.test_qlattice_worker#test_the_stand_in_model_predicts_as_the_real_one",
        "tests.test_eval.test_qlattice_worker#test_a_real_fit_returns_a_string_that_computes_the_model",
        "tests.test_eval.test_rilsrols_worker#test_the_stand_in_matches_the_real_regressor",
        "tests.test_eval.test_tisr_worker#test_the_stand_in_reports_what_the_real_environment_reports",
        "tests.test_pairstats_parity#test_pairstats_equals_the_exporter_on_real_rows");
    static final Map<String, String> NUMERIC_ENVIRONMENT = Map.of(
        "OPENBLAS_CORETYPE", "Haswell", "NPY_DISABLE_CPU_FEATURES", "X86_V4 AVX512_ICL AVX512_SPR");
    static final Map<String, String> FIXTURE_VERSIONS = Map.of(
        "numpy", "2.5.5", "scipy", "1.18.1", "simplipy", "0.15.1", "symbolic-data", "0.19.0");
    private static final String ENVIRONMENT = """
        import contextlib, importlib.metadata as m, importlib.util, io, json, os, platform, socket, sys
        import numpy, scipy
        names = sorted({d.metadata['Name'] for d in m.distributions() if d.metadata['Name']})
        result = dict(python=sys.version, executable=sys.executable, platform=platform.platform(),
                      packages={n:m.version(n) for n in names},
                      srbf_origin=importlib.util.find_spec('srbf').origin,
                      numeric_environment={k:os.environ[k] for k in ('OPENBLAS_CORETYPE','NPY_DISABLE_CPU_FEATURES')})
        try:
            with socket.socket(socket.AF_UNIX): pass
            result['af_unix'] = True
        except OSError as error:
            result['af_unix'] = False
            result['af_unix_error'] = str(error)
        stream = io.StringIO()
        with contextlib.redirect_stdout(stream):
            numpy.show_runtime()
            scipy.show_config()
        result['numeric_runtime'] = stream.getvalue()
        print(json.dumps(result, indent=2))
        """;

    @Test
    void provisionEnvironment() throws Exception {
        if (!Boolean.getBoolean("regelsuche.srbf.provision")) {
            return; // Local users can supply an already prepared, independently inventoried interpreter.
        }
        Path root = repositoryRoot();
        Path python = requiredPath("regelsuche.srbf.python");
        Path prefix = environmentPrefix(python);
        if (Files.exists(prefix)) {
            throw new IOException("Provisioning refuses to replace an existing environment: " + prefix);
        }
        Path destination = Path.of(output(root) + "-environment");
        Files.createDirectories(destination.getParent());
        Files.createDirectory(destination);
        ObjectNode report = JSON.createObjectNode();
        report.put("schema", "regelsuche-srbf-environment/v1");
        report.put("checkout", requiredPath("regelsuche.srbf.checkout").toString());
        report.put("python", python.toString());
        report.put("upstream_commit", JSON.readTree(root.resolve("research/srbf/upstream.json").toFile()).required("commit").asText());
        report.put("prepared", false);
        Run run = new Run(destination, report);
        write(run);
        verifySource(run);
        String bootstrap = System.getProperty("regelsuche.srbf.bootstrapPython", "python3");
        requireSuccess(command(run, "bootstrap-version", List.of(bootstrap, "-c",
            "import sys; assert sys.version_info[:2] == (3,12), sys.version; print(sys.version)"), Duration.ofSeconds(15)), "bootstrap-version");
        requireSuccess(command(run, "venv", List.of(bootstrap, "-m", "venv", prefix.toString()), Duration.ofSeconds(30)), "venv");
        requireSuccess(command(run, "torch-cpu", List.of(python.toString(), "-m", "pip", "install",
            "torch==2.15.0+cpu", "--index-url", "https://download.pytorch.org/whl/cpu"), Duration.ofMinutes(4)), "torch-cpu");
        requireSuccess(command(run, "framework-packages", List.of(python.toString(), "-m", "pip", "install", "-r",
            root.resolve("research/srbf/qualification-requirements.txt").toString(), "-e", run.checkout() + "[analysis]"),
            Duration.ofMinutes(4)), "framework-packages");
        verifySource(run);
        report.put("prepared", true);
        write(run);
    }

    @Test
    void prepare() throws Exception {
        Path root = repositoryRoot();
        Path output = output(root);
        Files.createDirectories(output.getParent());
        Files.createDirectory(output);
        Path checkout = requiredPath("regelsuche.srbf.checkout");
        Path python = requiredPath("regelsuche.srbf.python");
        String commit = JSON.readTree(root.resolve("research/srbf/upstream.json").toFile()).required("commit").asText();
        ObjectNode report = JSON.createObjectNode();
        report.put("schema", "regelsuche-srbf-qualification/v1");
        report.put("run_id", output.getFileName().toString());
        report.put("upstream_commit", commit);
        report.put("checkout", checkout.toString());
        report.put("python", python.toString());
        report.put("qualified", false);
        report.put("scope", "original pre-commit and every collected upstream test; stored fitter replays are "
            + "framework qualification only, never Regelsuche training or parameter selection");
        report.putObject("phases");
        report.put("historical_commit", HISTORICAL_COMMIT);
        report.put("pytest_environment", "PYTEST_ADDOPTS and PYTEST_PLUGINS removed; automatic plugin loading disabled");
        report.put("precommit_environment", "SKIP removed so all original configured hooks run");
        Run run = new Run(output, report);
        write(run);
        verifySource(run);
        requireSuccess(command(run, "historical-git-blob", List.of("git", "cat-file", "-e",
            HISTORICAL_COMMIT + ":src/srbf/aggregate.py"), Duration.ofSeconds(15)), "historical-git-blob");
        requireSuccess(command(run, "environment", List.of(python.toString(), "-c", ENVIRONMENT), Duration.ofSeconds(45)), "environment");
        JsonNode environment = JSON.readTree(output.resolve("environment.log").toFile());
        validateEnvironment(environment, checkout);
        report.set("environment", environment);
        requireSuccess(command(run, "precommit", List.of(python.toString(), "-m", "pre_commit", "run", "--all-files"), Duration.ofMinutes(7)), "precommit");
        verifySource(run);
        requireSuccess(command(run, "collection", List.of(python.toString(), "-m", "pytest", "--collect-only", "-q", "tests"), Duration.ofMinutes(1)), "collection");
        List<String> nodes = Files.readAllLines(output.resolve("collection.log")).stream()
            .filter(line -> line.startsWith("tests/") && line.contains("::")).toList();
        if (nodes.size() != COLLECTED_TESTS || nodes.stream().distinct().count() != nodes.size()) {
            throw new IOException("Pinned upstream collection must contain all " + COLLECTED_TESTS + " unique test nodes");
        }
        report.set("collected_nodes", JSON.valueToTree(nodes));
        report.set("cohorts", JSON.valueToTree(partition(nodes.stream().map(node -> node.substring(0, node.indexOf("::"))).distinct().sorted().toList())));
        report.withObject("phases").put("prepare", 0);
        write(run);
    }

    @Test void core() throws Exception { cohort("core"); }
    @Test void fixtures() throws Exception { cohort("fixtures"); }
    @Test void draws() throws Exception { cohort("draws"); }
    @Test void eval0() throws Exception { cohort("eval0"); }
    @Test void eval1() throws Exception { cohort("eval1"); }
    @Test void eval2() throws Exception { cohort("eval2"); }

    private static void cohort(String name) throws Exception {
        Run run = resume();
        verifySource(run);
        JsonNode phases = run.report().required("phases");
        List<String> predecessors = new ArrayList<>(List.of("prepare"));
        predecessors.addAll(COHORTS.subList(0, COHORTS.indexOf(name)));
        if (!phases.has("prepare") || phases.size() != predecessors.size()
                || predecessors.stream().anyMatch(previous -> !phases.has(previous))) {
            throw new IOException("Cohort lacks this invocation's complete predecessor records: " + name);
        }
        ArrayList<String> command = new ArrayList<>(List.of(run.python(), "-m", "pytest", "-q", "--tb=short", "-r", "fEs",
            "--junitxml=" + run.output().resolve(name + ".xml")));
        for (JsonNode file : run.report().required("cohorts").required(name)) {
            command.add(file.asText());
        }
        int exit = command(run, name, command, Duration.ofMinutes(8));
        run.report().withObject("phases").put(name, exit);
        write(run); // Retain a failing cohort and still execute the other disjoint cohorts.
        verifySource(run);
    }

    @Test
    void complete() throws Exception {
        Run run = resume();
        verifySource(run);
        JsonNode phases = run.report().required("phases");
        boolean success = phases.size() == COHORTS.size() + 1 && phases.path("prepare").asInt(-1) == 0;
        Set<String> remaining = new HashSet<>();
        for (JsonNode node : run.report().required("collected_nodes")) {
            remaining.add(collectedCaseKey(node.asText()));
        }
        success &= remaining.size() == COLLECTED_TESTS;
        int tests = 0;
        int observed = 0;
        int skipped = 0;
        for (String cohort : COHORTS) {
            success &= phases.path(cohort).asInt(-1) == 0;
            Path xml = run.output().resolve(cohort + ".xml");
            if (!Files.isRegularFile(xml)) {
                success = false;
                continue;
            }
            var document = MavenPomTestSupport.parse(xml);
            var cases = document.getElementsByTagName("testcase");
            observed += cases.getLength();
            for (int index = 0; index < cases.getLength(); index++) {
                var test = (org.w3c.dom.Element) cases.item(index);
                String key = test.getAttribute("classname") + "#" + test.getAttribute("name");
                success &= remaining.remove(key); // Duplicates cannot compensate for missing tests.
                var skips = test.getElementsByTagName("skipped");
                if (skips.getLength() != 0) {
                    skipped++;
                    success &= skips.getLength() == 1 && allowedSkip(key, ((org.w3c.dom.Element) skips.item(0)).getAttribute("type"));
                }
            }
            var suites = document.getElementsByTagName("testsuite");
            for (int index = 0; index < suites.getLength(); index++) {
                var suite = (org.w3c.dom.Element) suites.item(index);
                tests += Integer.parseInt(suite.getAttribute("tests"));
                success &= Integer.parseInt(suite.getAttribute("failures")) == 0
                    && Integer.parseInt(suite.getAttribute("errors")) == 0;
            }
        }
        success &= tests == COLLECTED_TESTS && observed == COLLECTED_TESTS && remaining.isEmpty();
        run.report().put("junit_tests", tests);
        run.report().put("observed_test_cases", observed);
        run.report().put("skipped_including_expected_xfail", skipped);
        run.report().put("qualified", success);
        write(run);
        if (!success) {
            throw new IOException("Full upstream qualification failed; unchanged cohort logs and XML: " + run.output());
        }
    }

    static Map<String, List<String>> partition(List<String> files) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        COHORTS.forEach(name -> result.put(name, new ArrayList<>()));
        int evaluation = 0;
        for (String file : files) {
            if (!file.matches("tests/(?:[A-Za-z0-9_]+/)*test_[A-Za-z0-9_]+\\.py")) {
                throw new IllegalArgumentException("Unexpected collected test path: " + file);
            }
            String cohort = file.equals("tests/test_fit_fixtures.py") ? "fixtures"
                : file.equals("tests/test_eval/test_draw_acceptance.py") ? "draws"
                : file.startsWith("tests/test_eval/") ? "eval" + evaluation++ % 3 : "core";
            result.get(cohort).add(file);
        }
        if (files.stream().distinct().count() != files.size() || result.values().stream().anyMatch(List::isEmpty)) {
            throw new IllegalArgumentException("Every cohort must be nonempty and every original test file assigned once");
        }
        return result;
    }

    static Path environmentPrefix(Path python) {
        if (!python.getFileName().toString().equals("python") || python.getParent() == null
                || !python.getParent().getFileName().toString().equals("bin") || python.getParent().getParent() == null) {
            throw new IllegalArgumentException("Provisioning requires a new <environment>/bin/python path");
        }
        return python.getParent().getParent();
    }

    static String collectedCaseKey(String node) {
        String[] parts = node.split("::");
        if (parts.length < 2 || !parts[0].endsWith(".py")) {
            throw new IllegalArgumentException("Expected a complete pytest node: " + node);
        }
        StringBuilder key = new StringBuilder(parts[0].substring(0, parts[0].length() - 3).replace('/', '.'));
        for (int index = 1; index < parts.length - 1; index++) {
            key.append('.').append(parts[index]);
        }
        return key + "#" + parts[parts.length - 1];
    }

    static boolean allowedSkip(String key, String type) {
        return type.equals("pytest.xfail") ? key.equals(EXPECTED_XFAIL)
            : type.equals("pytest.skip") && OPTIONAL_SKIPS.contains(key);
    }

    static void configureEnvironment(Map<String, String> environment, Path checkout, Path output) {
        environment.remove("PYTEST_ADDOPTS");
        environment.remove("PYTEST_PLUGINS");
        environment.remove("SKIP");
        environment.putAll(NUMERIC_ENVIRONMENT);
        environment.put("SRBF_ROOT", checkout.toString());
        environment.put("PYTEST_DISABLE_PLUGIN_AUTOLOAD", "1");
        environment.put("MPLCONFIGDIR", output.resolve("matplotlib").toString());
    }

    static void validateEnvironment(JsonNode environment, Path checkout) throws IOException {
        for (var entry : FIXTURE_VERSIONS.entrySet()) {
            if (!environment.path("packages").path(entry.getKey()).asText().equals(entry.getValue())) {
                throw new IOException("Fixture dependency mismatch: " + entry.getKey());
            }
        }
        if (!environment.path("af_unix").asBoolean()) {
            throw new IOException("The unchanged upstream multiprocessing tests require AF_UNIX: "
                + environment.path("af_unix_error").asText());
        }
        if (!Path.of(environment.path("srbf_origin").asText()).toAbsolutePath().normalize()
                .equals(checkout.resolve("src/srbf/__init__.py").toAbsolutePath().normalize())) {
            throw new IOException("Framework interpreter must import the pinned checkout");
        }
        for (var entry : NUMERIC_ENVIRONMENT.entrySet()) {
            if (!environment.path("numeric_environment").path(entry.getKey()).asText().equals(entry.getValue())) {
                throw new IOException("Original upstream numeric runtime pin missing: " + entry.getKey());
            }
        }
    }

    private static void verifySource(Run run) throws Exception {
        try (Git git = Git.open(run.checkout().toFile())) {
            var status = git.status().call();
            if (!git.getRepository().resolve("HEAD").name().equals(run.report().required("upstream_commit").asText())
                    || !status.getUncommittedChanges().isEmpty() || !status.getConflicting().isEmpty()
                    || status.getUntracked().stream().anyMatch(file -> file.startsWith("tests/") && file.endsWith(".py"))) {
                throw new IOException("Qualification requires the unchanged exact upstream source and tests");
            }
        }
    }

    private static int command(Run run, String name, List<String> arguments, Duration timeout) throws Exception {
        Files.writeString(run.output().resolve(name + ".command.json"), JSON.writeValueAsString(arguments) + "\n");
        ProcessBuilder builder = new ProcessBuilder(arguments).directory(run.checkout().toFile()).redirectErrorStream(true)
            .redirectOutput(run.output().resolve(name + ".log").toFile());
        configureEnvironment(builder.environment(), run.checkout(), run.output());
        Process process = builder.start();
        try {
            return process.waitFor(timeout.toSeconds(), TimeUnit.SECONDS) ? process.exitValue() : 124;
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
        }
    }

    private static void requireSuccess(int code, String phase) throws IOException {
        if (code != 0) {
            throw new IOException("SRBF " + phase + " failed with exit " + code + "; see the retained phase log");
        }
    }

    private static Run resume() throws Exception {
        Path output = output(repositoryRoot());
        ObjectNode report = (ObjectNode) JSON.readTree(output.resolve("manifest.json").toFile());
        if (!report.path("schema").asText().equals("regelsuche-srbf-qualification/v1")
                || !report.path("run_id").asText().equals(output.getFileName().toString()) || report.path("qualified").asBoolean()
                || !report.path("checkout").asText().equals(requiredPath("regelsuche.srbf.checkout").toString())
                || !report.path("python").asText().equals(requiredPath("regelsuche.srbf.python").toString())) {
            throw new IOException("Qualification cannot reuse another invocation's report or environment");
        }
        return new Run(output, report);
    }

    private static Path requiredPath(String property) {
        String value = System.getProperty(property, "");
        if (value.isBlank()) {
            throw new IllegalArgumentException("Set " + property + " to the prepared local qualification path");
        }
        return Path.of(value).toAbsolutePath().normalize();
    }

    private static Path output(Path root) {
        String id = System.getProperty("regelsuche.srbf.runId", "");
        if (!id.matches("[0-9]{8}-[0-9]{6}-[0-9]{3}")) {
            throw new IllegalArgumentException("Use the srbf-qualification Maven profile for a fresh invocation ID");
        }
        return root.resolve("maven-build-contract/target/srbf-qualification/run-" + id);
    }

    private static void write(Run run) throws IOException {
        Files.writeString(run.output().resolve("manifest.json"), JSON.writerWithDefaultPrettyPrinter().writeValueAsString(run.report()) + "\n");
    }

    private record Run(Path output, ObjectNode report) {
        Path checkout() { return Path.of(report.required("checkout").asText()); }
        String python() { return report.required("python").asText(); }
    }
}
