package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

/** Pins the lifecycle boundaries whose actual execution is covered by the aggregate IT. */
class MavenReleaseReadinessLifecycleContractTest {
    private static final String PLUGINS = "/project/build/plugins/plugin";

    @Test
    void actualAppProducerUsesAMavenOwnedOutput() throws Exception {
        Document app = pom("app");
        assertEquals("${project.build.directory}/reports/hidden-rule-pilot", value(app,
            PLUGINS + "[artifactId='maven-surefire-plugin']/configuration/systemPropertyVariables/"
                + "regelsuche.hiddenRulePilot.outputDirectory"));
        freshOutput(app, "delete-stale-hidden-rule-evidence", "app/target/reports/hidden-rule-pilot");
    }

    @Test
    void qualifiedReleaseVerificationIsMandatoryAfterItsActualProducers() throws Exception {
        Document aggregate = pom("regelsuche-quality-aggregate");
        for (String dependency : List.of("regelsuche-app", "regelsuche-release")) {
            assertEquals("test", value(aggregate,
                "/project/dependencies/dependency[artifactId='" + dependency + "']/scope"));
        }
        String execution = PLUGINS + "[artifactId='maven-failsafe-plugin']/executions/"
            + "execution[id='verify-qualified-release-readiness']";
        assertImmediateDecision(aggregate, execution);
        assertEquals("de.regelsuche.quality.aggregate.MavenQualifiedReleaseReadinessIT",
            value(aggregate, execution + "/configuration/test"));
        for (String flag : List.of("skip", "skipTests", "skipITs"))
            assertEquals("false", value(aggregate, execution + "/configuration/" + flag));
        for (String flag : List.of("failIfNoTests", "failIfNoSpecifiedTests"))
            assertEquals("true", value(aggregate, execution + "/configuration/" + flag));
        assertEquals("@{argLine} --enable-native-access=ALL-UNNAMED",
            value(aggregate, execution + "/configuration/argLine"));
        assertEquals("${maven.multiModuleProjectDirectory}", value(aggregate,
            execution + "/configuration/systemPropertyVariables/regelsuche.repositoryRoot"));
        assertEquals("${project.build.directory}/failsafe-reports/qualified-release-summary.xml",
            value(aggregate, execution + "/configuration/summaryFile"));
        freshOutput(aggregate, "delete-stale-qualified-release-evidence",
            "regelsuche-quality-aggregate/target/reports/release-readiness-qualified");
    }

    @Test
    void failuresStopBeforeIndependentProductBuildsAndNativeChecksRetainJacoco() throws Exception {
        Document aggregate = pom("regelsuche-quality-aggregate");
        String full = "/project/profiles/profile[id='full']/build/plugins/"
            + "plugin[artifactId='maven-failsafe-plugin']/executions/execution";
        assertEquals("verify-maven-script-evidence", value(aggregate, full + "[1]/id"));
        assertEquals("verify-maven-public-reproduction", value(aggregate, full + "[last()]/id"));
        for (String id : List.of("verify-maven-script-evidence", "verify-native-ai-knowledge-and-maven-supply-chain",
                "verify-native-module-coverage", "verify-installed-python-client")) {
            String execution = full + "[id='" + id + "']";
            assertImmediateDecision(aggregate, execution);
            assertEquals("1", value(aggregate, "count(" + execution
                + "/following-sibling::execution[id='verify-maven-public-reproduction'])"));
            assertEquals("false", value(aggregate, execution + "/configuration/skipTests"));
            for (String flag : List.of("failIfNoTests", "failIfNoSpecifiedTests"))
                assertEquals("true", value(aggregate, execution + "/configuration/" + flag));
        }
        assertEquals("${project.build.directory}/failsafe-reports/script-evidence-summary.xml", value(aggregate,
            full + "[id='verify-maven-script-evidence']/configuration/summaryFile"));
        assertEquals("@{argLine} --enable-native-access=ALL-UNNAMED", value(aggregate,
            full + "[id='verify-maven-public-reproduction']/configuration/argLine"));
        assertEquals("${project.build.directory}/failsafe-reports/public-reproduction-summary.xml", value(aggregate,
            full + "[id='verify-maven-public-reproduction']/configuration/summaryFile"));
        assertEquals("0", value(aggregate, "count(" + PLUGINS
            + "[artifactId='maven-surefire-plugin']/executions/execution[id='verify-qualified-release-readiness'])"));
        assertEquals("package", value(aggregate, PLUGINS
            + "[artifactId='maven-surefire-plugin']/executions/execution[id='verify-distribution-archives']/phase"));
    }

    private static void assertImmediateDecision(Document document, String execution) throws Exception {
        assertEquals("integration-test", value(document, execution + "/phase"));
        assertEquals("2", value(document, "count(" + execution + "/goals/goal)"));
        assertEquals("integration-test", value(document, execution + "/goals/goal[1]"));
        assertEquals("verify", value(document, execution + "/goals/goal[2]"));
    }

    @Test
    void bothOrdinaryAndFullLifecyclesReachTheAggregateWithoutAnOptIn() throws Exception {
        Document parent = pom("");
        for (String profile : List.of("product-reactor", "full")) {
            assertEquals("regelsuche-quality-aggregate", value(parent,
                "/project/profiles/profile[id='" + profile + "']/modules/"
                    + "module[text()='regelsuche-quality-aggregate']"));
        }
        assertEquals("true", value(parent,
            "/project/profiles/profile[id='product-reactor']/activation/activeByDefault"));
    }

    private static void freshOutput(Document document, String id, String directory) throws Exception {
        String execution = PLUGINS + "[artifactId='maven-clean-plugin']/executions/execution[id='" + id + "']";
        assertEquals("initialize", value(document, execution + "/phase"));
        assertEquals("clean", value(document, execution + "/goals/goal"));
        assertEquals("true", value(document, execution + "/configuration/excludeDefaultDirectories"));
        assertEquals("1", value(document, "count(" + execution + "/configuration/filesets/fileset)"));
        assertEquals("${maven.multiModuleProjectDirectory}",
            value(document, execution + "/configuration/filesets/fileset/directory"));
        assertEquals("2", value(document, "count(" + execution + "/configuration/filesets/fileset/includes/include)"));
        assertEquals(directory, value(document, execution + "/configuration/filesets/fileset/includes/include[1]"));
        assertEquals(directory + "/**", value(document, execution + "/configuration/filesets/fileset/includes/include[2]"));
        assertEquals("false", value(document, execution + "/configuration/filesets/fileset/followSymlinks"));
    }

    private static Document pom(String module) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot"));
        return factory.newDocumentBuilder().parse(root.resolve(module).resolve("pom.xml").toFile());
    }

    private static String value(Document document, String expression) throws Exception {
        return XPathFactory.newInstance().newXPath().evaluate(expression, document).trim();
    }
}
