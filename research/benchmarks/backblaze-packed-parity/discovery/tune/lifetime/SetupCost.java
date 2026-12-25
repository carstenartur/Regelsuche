package tuning;

import com.backblaze.erasure.Galois;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
public class SetupCost {
    // Isolate only the additional vector table build with classes already warm.
    private final CompactPREFERRED adapter = new CompactPREFERRED();

    @Benchmark public Object buildTables() {
        java.util.Arrays.fill(adapter.lo, null);
        adapter.build(Galois.MULTIPLICATION_TABLE, Choices.MATRIX);
        return adapter;
    }
}
