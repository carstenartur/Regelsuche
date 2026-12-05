package de.regelsuche.sdk.optimization.design;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MeasurementToolsTest {
    @TempDir Path directory;
    private record Run(int status, String out, String err) {}
    private static Run run(String... args) {
        var out = new ByteArrayOutputStream();
        var err = new ByteArrayOutputStream();
        int status = MeasurementTools.run(args, new PrintStream(out, true, StandardCharsets.UTF_8),
            new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Run(status, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    @Test void replayCanCertifyImpossibilityAndNamedProbe() throws Exception {
        var f = directory.resolve("samples.tsv");
        Files.writeString(f, "id\tclass\tbaseline\tleft\tright\r\na\tX\t\t0\t0.2\r\nb\tY\t\t0\t0.5\r\n");
        var good = run("table", f.toString(), "1", "0.14");
        assertEquals(0, good.status(), good.err());
        assertTrue(good.out().contains("probe\tright\n"));
        assertTrue(good.out().contains("gap\t3/10\n"));
        assertTrue(good.out().contains("VERIFIED_EXHAUSTIVE_OPTIMUM"));
        assertTrue(run("table", f.toString(), "1", "0.15").out().contains("alias\ta\tb\n"));
        Files.writeString(f,"id\tclass\tbaseline\na\tX\t1\nb\tY\t2\n");
        assertTrue(run("table", f.toString(), "0", "1").out().contains("BASELINE_SUFFICIENT"));
        Files.writeString(f,"id\tclass\tbaseline\tx\na\tb\t\n");
        assertEquals(2, run("table",f.toString(),"0","0").status());
    }

    @Test void distinguishesEmptyObservationsInvalidInputsAndBudgetStops() {
        assertTrue(run("av-decode","1/2","1/2","","","00:11","11:00").out().contains("posteriorPerWinner\t1/2"));
        assertTrue(run("av-decode","0","0","","","00:11","11:00").out().contains("IMPOSSIBLE_OBSERVATION"));
        assertEquals(2, run("av-decode","0","0","2","","00:11","11:00").status());
        var limited = run("av-balanced","8","4","0.5","0.5");
        assertEquals(3, limited.status());
        assertTrue(limited.err().contains("CANDIDATE_LIMIT"));
        assertEquals(0, run("av-design","2","1/2","1/2","00","11").status());
    }

    @Test void selectedLightIdsMatchReadingsRegardlessOfArgumentOrder() throws Exception {
        var file = directory.resolve("calibration.tsv");
        Files.write(file,List.of("id\tx\ty\tz","a\t0.6\t0\t0.8","b\t0\t0.6\t0.8",
            "c\t-0.6\t0\t0.8","d\t0.48\t0.64\t0.6","e\t-0.64\t0.48\t0.6","f\t-0.48\t-0.64\t0.6"));
        assertTrue(run("light-design", file.toString()).out().contains("robust\t1"));
        var result = run("light-decode", file.toString(), "0", "f=5","c=5","b=5","e=5","d=93","a=5");
        assertEquals(0,result.status(),result.err());
        assertTrue(result.out().contains("ambient\t5\t5"));
        assertTrue(result.out().contains("gz\t0\t0"));
        assertEquals(2,run("light-decode",file.toString(),"0","a=1","a=1","b=2","c=3","e=4","f=5").status());
    }
}
