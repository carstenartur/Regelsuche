package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

class MavenWebAssetParityContractTest {
  @Test
  void cytoscapePackagingUsesOneMavenVersionAndReplacesTheRetainedSnapshot() throws Exception {
    var root = MavenPomTestSupport.repositoryRoot();
    var model = MavenVersionTestSupport.model(root.resolve("app/pom.xml"));
    MavenVersionTestSupport.property(model, "cytoscape.version");
    var unpack = execution(model, "unpack-cytoscape-assets");
    assertEquals("generate-resources", MavenPomTestSupport.directChildText(unpack, "phase"));
    assertEquals(List.of("unpack"), MavenVersionTestSupport.elements(unpack, "goal").stream()
        .map(n -> n.getTextContent().trim()).toList());
    var artifact = MavenVersionTestSupport.unique(MavenVersionTestSupport.coordinates(unpack,
        "artifactItem", "org.webjars.npm:cytoscape"), "Cytoscape WebJar");
    assertEquals("${cytoscape.version}", MavenPomTestSupport.directChildText(artifact, "version"));
    String includes = MavenPomTestSupport.directChildText(artifact, "includes");
    for (String file : List.of("dist/cytoscape.min.js", "LICENSE", "README.md"))
      assertTrue(includes.contains("META-INF/resources/webjars/cytoscape/${cytoscape.version}/" + file), file);

    var copy = execution(model, "copy-cytoscape-assets");
    assertEquals("process-resources", MavenPomTestSupport.directChildText(copy, "phase"));
    var config = MavenPomTestSupport.directChild(copy, "configuration");
    assertEquals("true", MavenPomTestSupport.directChildText(config, "overwrite"));
    assertEquals("${project.build.outputDirectory}/web/vendor/cytoscape",
        MavenPomTestSupport.directChildText(config, "outputDirectory"));
    for (var directory : MavenVersionTestSupport.elements(config, "directory"))
      assertTrue(directory.getTextContent().trim().startsWith(
          "${project.build.directory}/generated-resources/cytoscape-webjar/META-INF/resources/webjars/cytoscape/${cytoscape.version}"));
    var resources = MavenPomTestSupport.directChild(MavenPomTestSupport.directChild(model, "build"), "resources");
    assertTrue(MavenVersionTestSupport.elements(resources, "exclude").stream()
        .anyMatch(n -> "web/vendor/cytoscape/**".equals(n.getTextContent().trim())),
        "the retained source snapshot must not override the versioned WebJar output");
  }

  private static Element execution(Element model, String id) {
    return MavenVersionTestSupport.unique(MavenVersionTestSupport.elements(model, "execution").stream()
        .filter(e -> id.equals(MavenPomTestSupport.directChildText(e, "id"))).toList(), id);
  }
}
