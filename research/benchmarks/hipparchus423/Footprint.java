package study;

import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.IdentityHashMap;

/** Separate JVM. Measure only objects reachable from the prepared plan. */
public final class Footprint {
    private static Instrumentation agent;
    private final IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<>();

    public static void premain(String args, Instrumentation instrumentation) {
        agent = instrumentation;
    }

    private long size(Object obj) throws IllegalAccessException {
        if (obj == null || seen.put(obj, Boolean.TRUE) != null) {
            return 0;
        }
        long bytes = agent.getObjectSize(obj);
        if (obj instanceof Object[] elements) {
            for (Object element : elements) {
                bytes += size(element);
            }
        } else if (!obj.getClass().isArray()) {
            for (Class<?> type = obj.getClass(); type != null; type = type.getSuperclass()) {
                for (Field field : type.getDeclaredFields()) {
                    if (!field.getType().isPrimitive() && !Modifier.isStatic(field.getModifiers())) {
                        field.setAccessible(true);
                        bytes += size(field.get(obj));
                    }
                }
            }
        }
        return bytes;
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        SetupCost setup = new SetupCost();
        setup.prepare();
        Object root = args[0].equals("series") ? setup.series() : setup.reference();
        Footprint graph = new Footprint();
        System.out.println(args[0] + " bytes=" + graph.size(root) + " objects=" + graph.seen.size());
    }
}
