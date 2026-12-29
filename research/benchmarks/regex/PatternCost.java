package benchmark;

import java.util.regex.Pattern;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
public class PatternCost {
    @Param({"1", "10", "100"})
    public int calls;
    private String regex = "[A-Z]{2}-[0-9]+";
    private String[] ids = {"AB-12", "bad"};

    @Benchmark
    public int compileEachTime() {
        int hits = 0;
        for (int i = 0; i < calls; i++) {
            if (Pattern.matches(regex, ids[i % 2])) hits++;
        }
        return hits;
    }

    @Benchmark
    public int compileOncePerBatch() {
        Pattern pattern = Pattern.compile(regex);
        int hits = 0;
        for (int i = 0; i < calls; i++) {
            if (pattern.matcher(ids[i % 2]).matches()) hits++;
        }
        return hits;
    }
}
