package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

/** Compare real executions, including parameterized duplicates, independently for each checkout. */
class PrReportParityIT {
    @Test
    void partitioningMustNotLoseAnySuccessfulTest() throws Exception {
        Path inputs = Path.of(System.getProperty("regelsuche.pr.inputs"));
        requireAll(inventory(inputs.resolve("control")), inventory(inputs.resolve("trial")));
    }

    static void requireAll(Map<String, Integer> control, Map<String, Integer> trial) {
        assertFalse(control.isEmpty(), "empty control");
        var missing = new TreeMap<String, Integer>();
        control.forEach((test, count) -> {
            int deficit = count - trial.getOrDefault(test, 0);
            if (deficit > 0) missing.put(test, deficit);
        });
        System.out.printf("Control passed: %d, trial passed: %d%n",
            control.values().stream().mapToInt(Integer::intValue).sum(),
            trial.values().stream().mapToInt(Integer::intValue).sum());
        assertTrue(missing.isEmpty(), () -> "missing executions: " + missing);
    }

    static Map<String, Integer> inventory(Path directory) throws Exception {
        var result = new TreeMap<String, Integer>();
        var factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var parser = factory.newDocumentBuilder();
        try (var files = Files.walk(directory)) {
            for (var file : files.filter(path -> path.getFileName().toString().matches("TEST-.*[.]xml")).toList()) {
                var relative = directory.relativize(file);
                if (relative.getNameCount() != 4 || !relative.getName(1).toString().equals("target")
                        || !relative.getName(2).toString().matches("(surefire|failsafe)-reports")) continue;
                var suite = parser.parse(file.toFile()).getDocumentElement();
                assertEquals("testsuite", suite.getTagName());
                assertEquals("0", suite.getAttribute("failures"), file.toString());
                assertEquals("0", suite.getAttribute("errors"), file.toString());
                var cases = suite.getElementsByTagName("testcase");
                for (int i = 0; i < cases.getLength(); i++) {
                    var item = (Element) cases.item(i);
                    assertEquals(0, item.getElementsByTagName("failure").getLength());
                    assertEquals(0, item.getElementsByTagName("error").getLength());
                    if (item.getElementsByTagName("skipped").getLength() == 0)
                        result.merge(relative.getName(0) + "/" + item.getAttribute("classname")
                            + "#" + item.getAttribute("name"), 1, Integer::sum);
                }
            }
        }
        return result;
    }
}
