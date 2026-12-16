package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Keeps SDK dependency downloads out of artifacts without dropping evidence. */
class MavenSdkEvidenceRetentionContractTest {
    private static final List<String> RETAINED = List.of(
        "target/ai-knowledge/**",
        "target/reports/quality/supply-chain/**",
        "build/reports/**",
        "**/target/reports/**",
        "**/build/reports/**",
        "public/**",
        "docs/generated/**",
        "build/proof-carrying-showcase/**",
        "build/reports/python-client/**",
        "app/target/reports/hidden-rule-pilot/**",
        "regelsuche-solver-ir/target/reports/solver-ir/**",
        "regelsuche-discovery/target/reports/domain-discovery/**",
        "regelsuche-jmh/target/reports/jmh/**",
        "regelsuche-sympy-jmh/target/reports/jmh/**",
        "regelsuche-browser-tests/target/reports/browser/**",
        "regelsuche-quality-aggregate/target/reports/release-readiness-qualified/**",
        "**/target/surefire-reports/**",
        "**/target/failsafe-reports/**",
        "**/target/discovery-artifacts/**",
        "public/maven-tests/**"
    );
    private static final List<String> EXCLUDED = List.of(
        "!build/reports/student-java-sdk/external-maven-local-repository/**",
        "!build/reports/student-java-sdk/generated-maven-local-repository/**",
        "!build/reports/student-java-sdk/hello-rule-java25-maven-local-repository/**",
        "!build/reports/student-java-sdk/finite-difference-domain-java25-maven-local-repository/**",
        "!build/reports/student-java-sdk/solver-adapter-java25-maven-local-repository/**",
        "!build/reports/student-java-sdk/number-theory-plan-java25-maven-local-repository/**",
        "!build/reports/student-java-sdk/extension-runtime-java25-maven-local-repository/**",
        "!build/reports/student-java-sdk/java-optimization-java25-maven-local-repository/**"
    );

    @Test
    void retainsNativeMavenEvidenceAndExcludesDisposableSdkCaches()
            throws Exception {
        String configured = System.getProperty("regelsuche.repositoryRoot");
        assertTrue(configured != null && !configured.isBlank(),
            "Maven must expose the repository root");
        String workflow = Files.readString(Path.of(configured).resolve(
            ".github/workflows/gradle.yml"));
        String retention = between(workflow,
            "      - name: Retain Maven product verification evidence\n",
            "\n  maven-git-free-verification:\n");
        assertTrue(retention.contains("actions/upload-artifact@"));
        assertTrue(retention.contains("include-hidden-files: true"),
            "hidden evidence must not be dropped to hide dependency caches");
        assertTrue(retention.contains("always() && !cancelled()"),
            "failed verification must still retain diagnostic evidence");
        String paths = between(retention,
            "          path: |\n", "          include-hidden-files:");
        validatePatterns(paths.lines().map(String::strip)
            .filter(line -> !line.isEmpty()).toList());
    }

    @Test
    void rejectsMissingEvidenceBroaderExclusionsAndReinclusion() {
        List<String> expected = expectedPatterns();
        validatePatterns(expected);

        List<String> missingCacheExclusion = new ArrayList<>(expected);
        missingCacheExclusion.remove(EXCLUDED.getFirst());
        assertThrows(AssertionError.class,
            () -> validatePatterns(missingCacheExclusion));

        List<String> broadExclusion = new ArrayList<>(expected);
        broadExclusion.set(broadExclusion.size() - 1,
            "!build/reports/student-java-sdk/**");
        assertThrows(AssertionError.class,
            () -> validatePatterns(broadExclusion));

        List<String> missingReports = new ArrayList<>(expected);
        missingReports.remove("**/target/surefire-reports/**");
        assertThrows(AssertionError.class, () -> validatePatterns(missingReports));

        List<String> laterReinclusion = new ArrayList<>(expected);
        laterReinclusion.add("build/reports/**");
        assertThrows(AssertionError.class,
            () -> validatePatterns(laterReinclusion));
    }

    private static void validatePatterns(List<String> patterns) {
        assertEquals(expectedPatterns(), patterns,
            "retain every evidence category; exclude only the eight SDK cache trees last");
    }

    private static List<String> expectedPatterns() {
        List<String> expected = new ArrayList<>(RETAINED);
        expected.addAll(EXCLUDED);
        return List.copyOf(expected);
    }

    private static String between(String text, String start, String end) {
        int from = text.indexOf(start);
        assertTrue(from >= 0, "missing retention boundary: " + start.strip());
        from += start.length();
        int to = text.indexOf(end, from);
        assertTrue(to > from, "missing retention boundary: " + end.strip());
        return text.substring(from, to);
    }
}
