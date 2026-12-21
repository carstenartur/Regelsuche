package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/** Current Maven resolver ownership; the actual graph join is exercised by MavenSupplyChainIT. */
class MavenParallelSupplyChainEvidenceContractTest {
    private static final String FULL = "/project/profiles/profile[id='full']";
    private static final String GRAPH_PLUGIN = FULL
        + "/build/plugins/plugin[artifactId='maven-dependency-plugin']";
    private static final String GRAPH = GRAPH_PLUGIN
        + "/executions/execution[id='export-current-maven-dependency-graph']";
    private static final String JOIN = FULL
        + "/build/plugins/plugin[artifactId='maven-failsafe-plugin']/executions/"
        + "execution[id='verify-native-ai-knowledge-and-maven-supply-chain']";

    @Test
    void fullReactorExportsUnfilteredGraphsInOwningProjects() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        Document parent = pom(root.resolve("pom.xml"));
        requireGraphProducer(parent);
        var inventory = new ObjectMapper().readTree(
            root.resolve("config/quality/supply-chain-maven-policy.json").toFile()).required("inventory");
        assertEquals("regelsuche-maven-dependency-tree", inventory.required("generator").asText());
        assertEquals(value(parent, "/project/properties/maven.dependency.plugin.version"),
            inventory.required("generatorVersion").asText());
        assertEquals("CycloneDX", inventory.required("format").asText());
        assertEquals("1.6", inventory.required("specVersion").asText());
        assertFalse(inventory.required("includeBomSerialNumber").booleanValue());
        assertFalse(inventory.required("includeBuildSystem").booleanValue());
        assertEquals("EXCLUDED_FROM_SEMANTIC_IDENTITY",
            inventory.required("rawTimestampTreatment").asText());
    }

    @Test
    void aggregateMustJoinFreshGraphsThroughItsOwnMandatoryAuthority() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        Document parent = pom(root.resolve("pom.xml"));
        Document aggregate = pom(root.resolve("regelsuche-quality-aggregate/pom.xml"));
        assertEquals("regelsuche-quality-aggregate", value(parent, FULL + "/modules/module[last()]"));
        assertEquals("test", value(aggregate,
            "/project/dependencies/dependency[artifactId='regelsuche-quality']/scope"));
        assertEquals("1", value(aggregate, "count(" + JOIN + ")"));
        assertEquals("integration-test", value(aggregate, JOIN + "/phase"));
        assertEquals("2", value(aggregate, "count(" + JOIN + "/goals/goal)"));
        assertEquals("integration-test", value(aggregate, JOIN + "/goals/goal[1]"));
        assertEquals("verify", value(aggregate, JOIN + "/goals/goal[2]"));
        assertTrue(List.of(value(aggregate, JOIN + "/configuration/test").split(","))
            .contains("de.regelsuche.quality.aggregate.MavenSupplyChainIT"));
        for (String flag : List.of("skip", "skipTests", "skipITs")) {
            assertEquals("false", value(aggregate, JOIN + "/configuration/" + flag));
        }
        for (String flag : List.of("failIfNoTests", "failIfNoSpecifiedTests")) {
            assertEquals("true", value(aggregate, JOIN + "/configuration/" + flag));
        }
        assertEquals("${maven.multiModuleProjectDirectory}",
            value(aggregate, JOIN + "/configuration/systemPropertyVariables/regelsuche.repositoryRoot"));
        assertEquals("${maven.build.timestamp}",
            value(aggregate, JOIN + "/configuration/systemPropertyVariables/regelsuche.reactorStart"));
        String cleanup = FULL + "/build/plugins/plugin[artifactId='maven-clean-plugin']/executions/"
            + "execution[id='delete-stale-native-quality-evidence']";
        assertEquals("initialize", value(aggregate, cleanup + "/phase"));
        String includes = cleanup + "/configuration/filesets/fileset/includes/include";
        for (String file : List.of("bom.json", "dependency-inventory.json", "resolution-inputs.json",
                "supply-chain-evidence.*", "vulnerability/latest.json")) {
            String output = "regelsuche-quality-aggregate/target/reports/quality/supply-chain/" + file;
            assertEquals("1", value(aggregate, "count(" + includes + "[text()='" + output + "'])"));
        }
        assertEquals("false", value(aggregate, cleanup + "/configuration/filesets/fileset/followSymlinks"));
    }

    @Test
    void rejectsFilteredSharedOrAccumulatedGraphExports() throws Exception {
        Document parent = pom(MavenPomTestSupport.repositoryRoot().resolve("pom.xml"));
        requireGraphProducer(parent);
        Element config = element(parent, GRAPH + "/configuration");
        Element scope = parent.createElement("scope");
        scope.setTextContent("runtime");
        config.appendChild(scope);
        assertThrows(AssertionError.class, () -> requireGraphProducer(parent));
        config.removeChild(scope);
        Element file = element(parent, GRAPH + "/configuration/outputFile");
        String original = file.getTextContent();
        file.setTextContent("${maven.multiModuleProjectDirectory}/target/shared-graph.json");
        assertThrows(AssertionError.class, () -> requireGraphProducer(parent));
        file.setTextContent(original);
        Element append = element(parent, GRAPH + "/configuration/appendOutput");
        append.setTextContent("true");
        assertThrows(AssertionError.class, () -> requireGraphProducer(parent));
        append.setTextContent("false");
        requireGraphProducer(parent);
    }

    private static void requireGraphProducer(Document parent) throws Exception {
        assertEquals("1", value(parent, "count(" + GRAPH + ")"));
        assertEquals("org.apache.maven.plugins", value(parent, GRAPH_PLUGIN + "/groupId"));
        assertNotEquals("false", value(parent, GRAPH_PLUGIN + "/inherited"));
        assertNotEquals("false", value(parent, GRAPH + "/inherited"));
        assertEquals("${maven.dependency.plugin.version}", value(parent,
            "/project/build/pluginManagement/plugins/plugin[artifactId='maven-dependency-plugin']/version"));
        assertEquals("prepare-package", value(parent, GRAPH + "/phase"));
        assertEquals("1", value(parent, "count(" + GRAPH + "/goals/goal)"));
        assertEquals("tree", value(parent, GRAPH + "/goals/goal"));
        assertEquals("json", value(parent, GRAPH + "/configuration/outputType"));
        assertEquals("${project.build.directory}/reports/quality/supply-chain/dependency-tree.json",
            value(parent, GRAPH + "/configuration/outputFile"));
        assertEquals("false", value(parent, GRAPH + "/configuration/appendOutput"));
        assertEquals("false", value(parent, GRAPH + "/configuration/verbose"));
        assertEquals("4", value(parent, "count(" + GRAPH + "/configuration/*)"),
            "no scope, inclusion, exclusion, skip or alternate resolver options");
        assertEquals("0", value(parent, "count(" + GRAPH_PLUGIN + "/configuration/*)"));
        assertEquals("0", value(parent, "count(/project/build/pluginManagement/plugins/"
            + "plugin[artifactId='maven-dependency-plugin']/configuration/*)"));
    }

    private static Document pom(Path file) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return factory.newDocumentBuilder().parse(file.toFile());
    }

    private static String value(Document document, String expression) throws Exception {
        return XPathFactory.newInstance().newXPath().evaluate(expression, document).trim();
    }

    private static Element element(Document document, String expression) throws Exception {
        return (Element) XPathFactory.newInstance().newXPath().evaluate(expression, document, XPathConstants.NODE);
    }
}
