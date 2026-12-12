package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.Test;

class MavenSrbfQualificationTest {
    @Test
    void inheritedPytestOptionsCannotNarrowOrReplaceTheFullQualification() {
        var environment = new HashMap<String, String>();
        environment.put("PYTEST_ADDOPTS", "-k never_run_a_fixture");
        environment.put("PYTEST_PLUGINS", "external_plugin");
        environment.put("SKIP", "flake8,mypy");
        environment.put("PYTEST_DISABLE_PLUGIN_AUTOLOAD", "0");
        MavenSrbfQualification.configureEnvironment(environment, Path.of("source"), Path.of("results"));
        assertFalse(environment.containsKey("PYTEST_ADDOPTS"));
        assertFalse(environment.containsKey("PYTEST_PLUGINS"));
        assertFalse(environment.containsKey("SKIP"));
        assertEquals("1", environment.get("PYTEST_DISABLE_PLUGIN_AUTOLOAD"));
        assertEquals("Haswell", environment.get("OPENBLAS_CORETYPE"));
    }

    @Test
    void historicalComparisonCannotBecomeAnAllowedSkipAndNodeIdentityIncludesClasses() {
        assertEquals("tests.test_eval.test_subprocess_adapter.TestHangPolicy#test_deadline[1]",
            MavenSrbfQualification.collectedCaseKey("tests/test_eval/test_subprocess_adapter.py::TestHangPolicy::test_deadline[1]"));
        assertFalse(MavenSrbfQualification.allowedSkip("tests.test_eval.test_problem_types_averaging#"
            + "test_without_types_or_with_one_the_average_is_103c0f90b_s_to_the_last_bit", "pytest.skip"));
        assertTrue(MavenSrbfQualification.allowedSkip(MavenSrbfQualification.EXPECTED_XFAIL, "pytest.xfail"));
        assertFalse(MavenSrbfQualification.allowedSkip(MavenSrbfQualification.EXPECTED_XFAIL, "pytest.skip"));
        assertEquals(10, MavenSrbfQualification.OPTIONAL_SKIPS.size());
        assertEquals(2324, MavenSrbfQualification.COLLECTED_TESTS);
    }

    @Test
    void hostedQualificationHasOnlyExplicitDispatchOrTheExactAuthorizedCreationTrigger() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        var workflow = new ObjectMapper(new YAMLFactory()).readTree(root.resolve(".github/workflows/gradle.yml").toFile());
        var job = workflow.required("jobs").required("qualify-srbf");
        assertEquals("(github.event_name == 'workflow_dispatch' && inputs.srbf_qualification) || "
            + "(github.event_name == 'create' && github.event.ref_type == 'branch' && github.event.ref == 'qualification/srbf-full-20261212')",
            job.required("if").asText().strip().replaceAll("\\s+", " "));
        assertEquals(1, job.required("permissions").size());
        assertEquals("read", job.required("permissions").required("contents").asText());
        boolean pinnedCheckout = false;
        boolean localEntry = false;
        for (var step : job.required("steps")) {
            if (step.path("with").path("repository").asText().equals("psaegert/srbf")) {
                assertEquals("aa0d6fa6a499eb890166553ade236c5390d72bd1", step.required("with").required("ref").asText());
                assertEquals(0, step.required("with").required("fetch-depth").asInt());
                pinnedCheckout = true;
            }
            if (step.path("run").asText().contains("-Psrbf-qualification")) {
                assertTrue(step.required("run").asText().startsWith("mvn --batch-mode --no-transfer-progress -pl maven-build-contract"));
                assertTrue(step.required("run").asText().contains("-Dregelsuche.srbf.provision=true"));
                localEntry = true;
            }
        }
        assertTrue(pinnedCheckout);
        assertTrue(localEntry);
    }

    @Test
    void provisioningNeedsAnExplicitVirtualEnvironmentInterpreter() {
        Path prefix = Path.of("new-framework").toAbsolutePath();
        assertEquals(prefix, MavenSrbfQualification.environmentPrefix(prefix.resolve("bin/python")));
        assertThrows(IllegalArgumentException.class,
            () -> MavenSrbfQualification.environmentPrefix(prefix.resolve("python")));
    }

    @Test
    void everyCollectedFileRunsOnceIncludingStoredFixturesAndLongDrawChecks() {
        List<String> files = List.of("tests/test_baselines/test_model.py", "tests/test_eval/test_a.py",
            "tests/test_eval/test_b.py", "tests/test_eval/test_c.py", "tests/test_eval/test_draw_acceptance.py",
            "tests/test_fit_fixtures.py", "tests/test_other.py");
        var cohorts = MavenSrbfQualification.partition(files);
        assertEquals(files.stream().sorted().toList(), cohorts.values().stream().flatMap(List::stream).sorted().toList());
        assertEquals(List.of("tests/test_fit_fixtures.py"), cohorts.get("fixtures"));
        assertEquals(List.of("tests/test_eval/test_draw_acceptance.py"), cohorts.get("draws"));
        var duplicate = new ArrayList<>(files);
        duplicate.add(files.getFirst());
        assertThrows(IllegalArgumentException.class, () -> MavenSrbfQualification.partition(duplicate));
        var traversal = new ArrayList<>(files);
        traversal.add("tests/../test_elsewhere.py");
        assertThrows(IllegalArgumentException.class, () -> MavenSrbfQualification.partition(traversal));
    }

    @Test
    void qualificationRequiresTheOriginalNumericalPinsSourceAndUnixSocketCapability() throws Exception {
        Path checkout = Path.of("qualification-source").toAbsolutePath();
        var environment = MavenSrbfQualification.JSON.createObjectNode();
        environment.set("packages", MavenSrbfQualification.JSON.valueToTree(MavenSrbfQualification.FIXTURE_VERSIONS));
        environment.set("numeric_environment", MavenSrbfQualification.JSON.valueToTree(MavenSrbfQualification.NUMERIC_ENVIRONMENT));
        environment.put("srbf_origin", checkout.resolve("src/srbf/__init__.py").toString());
        environment.put("af_unix", true);
        MavenSrbfQualification.validateEnvironment(environment, checkout);
        environment.put("af_unix", false);
        assertThrows(IOException.class, () -> MavenSrbfQualification.validateEnvironment(environment, checkout));
        environment.put("af_unix", true);
        environment.withObject("packages").put("numpy", "2.3.5");
        assertThrows(IOException.class, () -> MavenSrbfQualification.validateEnvironment(environment, checkout));
        environment.withObject("packages").put("numpy", "2.5.5");
        environment.withObject("numeric_environment").put("OPENBLAS_CORETYPE", "SkylakeX");
        assertThrows(IOException.class, () -> MavenSrbfQualification.validateEnvironment(environment, checkout));
        environment.withObject("numeric_environment").put("OPENBLAS_CORETYPE", "Haswell");
        environment.put("srbf_origin", checkout.resolve("old/src/srbf/__init__.py").toString());
        assertThrows(IOException.class, () -> MavenSrbfQualification.validateEnvironment(environment, checkout));
    }
}
