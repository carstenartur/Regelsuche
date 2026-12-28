package study;

import java.lang.reflect.Method;
import org.hipparchus.analysis.differentiation.*;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
public class SetupCost {
    private DSFactory factory;
    private Method method;

    @Setup
    public void prepare() throws ReflectiveOperationException {
        factory = new DSFactory(3, 8);
        method = DSCompiler.class.getDeclaredMethod("getRebaser", DSCompiler.class);
        method.setAccessible(true);
    }

    @Benchmark
    public Object reference() throws ReflectiveOperationException {
        return method.invoke(factory.getCompiler(), factory.getCompiler());
    }

    @Benchmark
    public Object series() {
        Candidate candidate = new Candidate();
        candidate.initialize(factory);
        return candidate;
    }
}
