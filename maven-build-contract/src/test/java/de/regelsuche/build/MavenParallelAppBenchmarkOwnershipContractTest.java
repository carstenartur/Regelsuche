package de.regelsuche.build;

import static de.regelsuche.build.MavenPomTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** The product job owns the frozen macro runs. Only that job has both Git history and the current App ZIP. */
class MavenParallelAppBenchmarkOwnershipContractTest {
    @Test
    void productJobRequiresBothFailsafeGoalsAndTheCurrentDistribution() throws Exception {
        var root = repositoryRoot();
        var pom = parse(root.resolve("regelsuche-quality-aggregate/pom.xml"));
        var result = (NodeList) XPathFactory.newInstance().newXPath().evaluate(
                "/*[local-name()='project']/*[local-name()='profiles']/*[local-name()='profile'][*[local-name()='id']='web-workbench-image']"
                        + "/*[local-name()='build']/*[local-name()='plugins']/*[local-name()='plugin'][*[local-name()='artifactId']='maven-failsafe-plugin']"
                        + "/*[local-name()='executions']/*[local-name()='execution'][*[local-name()='id']='verify-app-macro-protocols']",
                pom, XPathConstants.NODESET);
        assertEquals(1, result.getLength());
        var execution = (Element) result.item(0);
        assertEquals("integration-test", directChildText(execution, "phase"));
        assertEquals(List.of("integration-test", "verify"),
                directChildTexts(directChild(execution, "goals"), "goal"));
        Element config = directChild(execution, "configuration");
        assertEquals("de.regelsuche.quality.aggregate.MavenMacroEvidenceIT", directChildText(config, "test"));
        for (String flag : Set.of("skip", "skipTests", "skipITs")) assertEquals("false", directChildText(config, flag));
        for (String flag : Set.of("failIfNoTests", "failIfNoSpecifiedTests")) assertEquals("true", directChildText(config, flag));
        Element props = directChild(config, "systemPropertyVariables");
        assertEquals("${maven.multiModuleProjectDirectory}", directChildText(props, "regelsuche.repositoryRoot"));
        assertEquals("${maven.build.timestamp}", directChildText(props, "regelsuche.reactorStart"));
        assertEquals("${releaseVersion}", directChildText(props, "regelsuche.productVersion"));
        String workflow = Files.readString(root.resolve(".github/workflows/gradle.yml"));
        String product = workflow.substring(workflow.indexOf("\n  maven-product-verification:"),
                workflow.indexOf("\n  maven-git-free-verification:"));
        assertTrue(product.contains("fetch-depth: 0"));
        assertTrue(product.contains("-Pfull,web-workbench-image,autopilot-container verify"));
        int start = workflow.indexOf("\n  pr-reactors:");
        String reactors = workflow.substring(start, workflow.indexOf("Retain the original full Maven reactor reports", start));
        assertTrue(reactors.contains("fetch-depth: 0"));
        int run = reactors.indexOf("-Pfull,pr-evidence,web-workbench-image,autopilot-container verify");
        assertTrue(run > 0);
        String step = reactors.substring(reactors.lastIndexOf("- name:", run), run);
        assertTrue(step.contains("if: matrix.source == 'product'"));
        assertEquals(1, reactors.lines().filter(line -> line.contains("web-workbench-image")).count());
    }
}
