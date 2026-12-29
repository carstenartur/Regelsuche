package qualification;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.*;
import jdk.jfr.*;
import jdk.jfr.consumer.*;

/** Reuse the JMH operations on a single platform thread. No timing scores here. */
public final class Allocations {
    private static final ThreadMXBean MX = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private static final int RUNS = 192;

    static Series series(String arm, int calls) throws Exception {
        Series s = new Series();
        s.arm = arm.equals("default") ? arm : "packed";
        s.calls = calls;
        s.init();
        s.series();
        s.verify();
        return s;
    }

    static void exact(int block, String arm, int n) throws Exception {
        Series s = series(arm,n);
        boolean fresh = !arm.equals("reuse");
        for (int i=-128;i<RUNS;i++) {
            if (fresh) s.reset();
            long begin = MX.getCurrentThreadAllocatedBytes();
            s.series();
            long bytes = MX.getCurrentThreadAllocatedBytes()-begin;
            if (begin<0 || bytes<0) throw new AssertionError();
            s.verify();
            if (i>=0) System.out.println(block+","+arm+","+n+","+i+","+bytes);
        }
    }

    static void sample(int block, Path path) throws Exception {
        Series s = series("packed",28);
        for (int i=0;i<256;i++) { s.reset(); s.series(); s.verify(); }
        try (Recording r = new Recording()) {
            r.enable("jdk.ObjectAllocationSample").with("throttle","off").withStackTrace();
            r.enable("jdk.DataLoss");
            r.start();
            for (int i=0;i<1600;i++) { s.reset(); s.series(); s.verify(); }
            r.stop();
            r.dump(path);
        }
        try (RecordingFile f = new RecordingFile(path)) {
            while (f.hasMoreEvents()) {
                RecordedEvent e=f.readEvent();
                if (e.getEventType().getName().equals("jdk.DataLoss")) throw new AssertionError();
                if (!e.getEventType().getName().equals("jdk.ObjectAllocationSample")) continue;
                StringJoiner stack = new StringJoiner("|");
                if (e.getStackTrace()!=null) for (RecordedFrame frame:e.getStackTrace().getFrames()) {
                    RecordedMethod m=frame.getMethod();
                    stack.add(m.getType().getName()+"::"+m.getName()+"@"+frame.getLineNumber());
                }
                String frames=stack.toString();
                if (frames.contains("qualification.Series::series@")) {
                    System.err.println(block+","+e.getLong("weight")+","+e.getClass("objectClass").getName()+","+frames);
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (!MX.isThreadAllocatedMemoryEnabled()) throw new IllegalStateException();
        int block=Integer.parseInt(args[0]);
        var arms=new ArrayList<>(List.of("default","packed","reuse"));
        Collections.rotate(arms,block);
        for (String arm:arms) for (int n:new int[]{1,28,64}) exact(block,arm,n);
        sample(block,Path.of(args[1]));
    }
}
