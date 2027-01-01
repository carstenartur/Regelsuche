package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.json.JsonReader;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class LeaderReportTest {
    @Test void standardReportIncludesAllRolesAndKeepsLegacyField() {
        var request = EquationSearchRequest.parse("STANDARD", Map.of(), 5000, 15000, false);
        var data = IntStream.range(0, 48).mapToObj(i -> i + "," + (2*i+1)).collect(Collectors.joining("\n"));
        var result = request.fit(data, 48, 1);
        var doc = new JsonReader(request.reportJson(result)).readObject();
        assertTrue(doc.containsKey("formula"));
        var leaders = assertInstanceOf(Map.class, doc.get("leaders"));
        for (String key : new String[]{"bestKnown", "forecast", "bestValidation", "simplest", "robust"}) {
            var role = assertInstanceOf(Map.class, leaders.get(key));
            assertTrue(role.containsKey("formula"));
            assertTrue(role.containsKey("knownRmse"));
        }
    }
}
