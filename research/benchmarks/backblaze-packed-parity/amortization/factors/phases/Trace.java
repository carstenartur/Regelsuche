package qualification;

import jdk.jfr.*;
import java.nio.file.Path;

public final class Trace {
    @Name("study.Arm") @StackTrace(false)
    static class Arm extends Event {
        String phase;
        int trial, calls, encoder;
    }
    static Arm begin(String phase, int trial, int calls, int encoder) {
        Arm e = new Arm();
        e.phase = phase;
        e.trial = trial;
        e.calls = calls;
        e.encoder = encoder;
        e.begin();
        return e;
    }
    public static void main(String[] args) throws Exception {
        try (Recording r = new Recording()) {
            r.enable(Arm.class).withoutThreshold();
            r.enable("jdk.Compilation").withoutThreshold();
            r.enable("jdk.Deoptimization").withStackTrace();
            r.enable("jdk.GarbageCollection").withoutThreshold();
            r.enable("jdk.DataLoss");
            r.start();
            Factors f = new Factors(Integer.parseInt(args[0])+100,"tiered");
            f.repeat("tiered",args[1]);
            r.stop();
            r.dump(Path.of(args[2]));
        }
    }
}
