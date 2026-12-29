package qualification;

import com.backblaze.erasure.Galois;
import de.regelsuche.math.algorithms.iteration.PackedParityPlan;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Modifier;
import java.util.IdentityHashMap;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReferenceArray;

/** Traverse only the plan and the private memo table, not a VM heap dump. */
public final class Footprint {
    private static Instrumentation agent;

    public static void premain(String args, Instrumentation inst) { agent = inst; }

    private static Object field(Class<?> type, Object instance, String name) throws Exception {
        var f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(instance);
    }

    private static long size(Object obj, IdentityHashMap<Object, Boolean> seen) throws Exception {
        if (obj == null || seen.put(obj,Boolean.TRUE)!=null) return 0;
        long bytes=agent.getObjectSize(obj);
        if (obj.getClass().isArray()) {
            if (obj instanceof Object[] values) for (Object value:values) bytes+=size(value,seen);
        } else {
            for (var f:obj.getClass().getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
                f.setAccessible(true);
                bytes+=size(f.get(obj),seen);
            }
        }
        return bytes;
    }

    static int occupied(AtomicReferenceArray<?> maps) {
        int count=0;
        if (maps!=null) for (int i=0;i<maps.length();i++) if (maps.get(i)!=null) count++;
        return count;
    }

    public static void main(String[] args) throws Exception {
        var trial=new Fixed();
        trial.calls=28;
        trial.variant=args[0];
        trial.init();
        trial.before();
        trial.series();
        trial.after();
        Object adapter=field(Series.class,trial.series,"adapter");
        Object plan=field(PackedCodingLoop.class,adapter,"cached");
        AtomicReferenceArray<?> maps=null;
        if (args[0].equals("cache") || args[0].equals("all") || args[0].equals("cold")) {
            maps=(AtomicReferenceArray<?>)field(PackedParityPlan.class,null,"MAPS");
        }
        int first=occupied(maps);
        var seen=new IdentityHashMap<Object,Boolean>();
        long planBytes=size(plan,seen);
        long union=planBytes+size(maps,seen);
        long mapBytes=size(maps,new IdentityHashMap<>());
        if (maps!=null) {
            var rng=new Random(87311);
            var matrix=new byte[4][17];
            for (int i=0;i<100 && occupied(maps)<maps.length();i++) {
                for (var row:matrix) rng.nextBytes(row);
                PackedParityPlan.prepare(Galois.MULTIPLICATION_TABLE,matrix,17,4).orElseThrow();
            }
            if (occupied(maps)!=256) throw new AssertionError();
        }
        System.out.println(args[0]+","+planBytes+","+mapBytes+","+union+","+first+","
            +occupied(maps)+","+size(maps,new IdentityHashMap<>()));
    }
}
