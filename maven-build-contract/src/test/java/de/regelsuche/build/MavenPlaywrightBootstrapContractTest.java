package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class MavenPlaywrightBootstrapContractTest {
  @Test
  void ciBootstrapUsesPinnedMavenCliWithoutCompilingTheMainReactor()
      throws Exception {
    Path root = repositoryRoot();
    var parent = MavenVersionTestSupport.model(root.resolve("pom.xml"));
    String version = MavenVersionTestSupport.property(parent, "playwright.version");
    MavenVersionTestSupport.managedDependency(parent, "com.microsoft.playwright:playwright", "playwright.version");
    var browser = MavenVersionTestSupport.model(root.resolve("regelsuche-browser-tests/pom.xml"));
    var dependency = MavenVersionTestSupport.dependency(browser, "com.microsoft.playwright:playwright");
    assertEquals("test", MavenPomTestSupport.directChildText(dependency, "scope"));
    var bootstrap = MavenVersionTestSupport.model(root.resolve("playwright-bootstrap/pom.xml"));
    String mavenBootstrap = Files.readString(
        root.resolve("playwright-bootstrap/pom.xml"));
    String workflow = Files.readString(
        root.resolve(".github/workflows/gradle.yml"));

    assertEquals(version, MavenVersionTestSupport.property(bootstrap, "playwright.version"),
        "the independent Maven bootstrap must use the managed browser version");
    assertEquals("pom", MavenPomTestSupport.directChildText(bootstrap, "packaging"));
    assertTrue(MavenPomTestSupport.directChild(bootstrap, "parent") == null,
        "the host-dependency bootstrap must not activate the product parent lifecycle");
    var cli = MavenVersionTestSupport.unique(MavenVersionTestSupport.elements(
        MavenPomTestSupport.directChild(bootstrap, "dependencies"), "dependency"), "isolated CLI dependency");
    assertEquals("com.microsoft.playwright", MavenPomTestSupport.directChildText(cli, "groupId"));
    assertEquals("playwright", MavenPomTestSupport.directChildText(cli, "artifactId"));
    assertEquals("${playwright.version}", MavenPomTestSupport.directChildText(cli, "version"));
    var visual = new ObjectMapper().readTree(root.resolve(
        "app/src/e2eTest/resources/screenshots/visual-regression-policy.json").toFile()).path("environment");
    assertEquals(version, visual.path("playwrightVersion").asText());
    assertTrue(visual.path("containerImage").asText().startsWith("mcr.microsoft.com/playwright/java:v" + version + "-"),
        "the actual visual worker image must match the managed Java client");
    assertTrue(mavenBootstrap.contains(
        "<mainClass>com.microsoft.playwright.CLI</mainClass>"));
    assertTrue(mavenBootstrap.contains("<argument>install-deps</argument>"));
    assertTrue(mavenBootstrap.contains("<argument>chromium</argument>"));
    assertTrue(mavenBootstrap.contains("<classpathScope>runtime</classpathScope>"));
    assertFalse(mavenBootstrap.contains("<modules>"),
        "the Maven bootstrap must not configure or compile the main reactor");
    assertEquals(3, occurrences(workflow, "-f playwright-bootstrap/pom.xml"),
        "the checkout, Git-free and trial reactors must use the independent Maven bootstrap");
    assertEquals(3, occurrences(workflow,
        "org.codehaus.mojo:exec-maven-plugin:" + MavenVersionTestSupport.property(bootstrap, "exec-maven-plugin.version") + ":java"),
        "the checkout, Git-free and trial reactors must run the pinned Maven CLI");
    assertFalse(workflow.contains(
        "./gradlew --no-daemon -p playwright-bootstrap "
            + "installPlaywrightHostDependencies --console=plain"),
        "no CI authority may invoke the Gradle Playwright bootstrap");
    assertFalse(
        workflow.contains(
            "./gradlew --no-daemon :app:installPlaywrightHostDependencies "
                + "--console=plain"),
        "CI must not compile the main reactor merely to install host libraries");
  }

  @Test
  void mavenPinsTheBrowserImageBeforeContainerStartup() throws Exception {
    Path root = repositoryRoot();
    var parent = MavenVersionTestSupport.model(root.resolve("pom.xml"));
    var browser = MavenVersionTestSupport.model(root.resolve("regelsuche-browser-tests/pom.xml"));
    var failsafe = MavenVersionTestSupport.plugin(browser, "org.apache.maven.plugins:maven-failsafe-plugin");
    var config = MavenPomTestSupport.directChild(failsafe, "configuration");
    var properties = MavenPomTestSupport.directChild(config, "systemPropertyVariables");
    assertEquals(List.of("${playwright.image}"),
        MavenPomTestSupport.directChildTexts(properties, "regelsuche.browser.image"));
    String image = new ObjectMapper().readTree(root.resolve(
        "app/src/e2eTest/resources/screenshots/visual-regression-policy.json").toFile())
        .required("environment").required("containerImage").textValue();
    var declared = MavenPomTestSupport.directChildTexts(
        MavenPomTestSupport.directChild(parent, "properties"), "playwright.image");
    String version = MavenVersionTestSupport.property(parent, "playwright.version");
    requireBinding(declared, version, image);
    assertThrows(AssertionError.class, () -> requireBinding(List.of(), version, image));
    assertThrows(AssertionError.class, () -> requireBinding(
        List.of(declared.getFirst(), declared.getFirst()), version, image));
    assertThrows(AssertionError.class, () -> requireBinding(List.of(image), version, image));
    assertThrows(AssertionError.class, () -> requireBinding(declared, version, image.substring(0, image.length() - 1)
        + (image.endsWith("0") ? "1" : "0")));
  }

  private static void requireBinding(List<String> declared, String version, String image) {
    String prefix = "mcr.microsoft.com/playwright/java:v" + version + "-noble@sha256:";
    assertTrue(image.startsWith(prefix));
    String digest = image.substring(prefix.length());
    assertTrue(digest.matches("[0-9a-f]{64}"));
    assertEquals(List.of(
        "mcr.microsoft.com/playwright/java:v${playwright.version}-noble@sha256:" + digest), declared);
  }

  private static int occurrences(String text, String value) {
    int count = 0;
    int offset = 0;
    while ((offset = text.indexOf(value, offset)) >= 0) {
      count++;
      offset += value.length();
    }
    return count;
  }

  private static Path repositoryRoot() {
    String configured = System.getProperty("regelsuche.repositoryRoot");
    assertNotNull(
        configured,
        "Maven must expose maven.multiModuleProjectDirectory to tests");
    return Path.of(configured).toAbsolutePath().normalize();
  }
}
